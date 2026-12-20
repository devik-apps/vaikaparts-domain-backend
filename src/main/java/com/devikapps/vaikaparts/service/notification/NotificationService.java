package com.devikapps.vaikaparts.service.notification;

import static com.devikapps.vaikaparts.model.classifier.NotificationChannelType.IN_APP;
import static com.devikapps.vaikaparts.model.classifier.NotificationChannelType.SMS;
import static com.devikapps.vaikaparts.model.classifier.NotificationChannelType.WEB_PUSH;
import static java.lang.String.format;
import static java.nio.charset.StandardCharsets.UTF_8;
import static java.util.UUID.nameUUIDFromBytes;
import static java.util.UUID.randomUUID;
import static org.owasp.encoder.Encode.forJava;

import com.devikapps.vaikaparts.endpoint.rest.controller.model.NotificationRequest;
import com.devikapps.vaikaparts.exception.ResourceNotFoundException;
import com.devikapps.vaikaparts.exception.UserNotFoundException;
import com.devikapps.vaikaparts.mapper.NotificationMapper;
import com.devikapps.vaikaparts.mapper.user.ManagerMapper;
import com.devikapps.vaikaparts.mapper.user.ResearcherMapper;
import com.devikapps.vaikaparts.mapper.user.SellerMapper;
import com.devikapps.vaikaparts.model.classifier.NotificationType;
import com.devikapps.vaikaparts.model.classifier.UserType;
import com.devikapps.vaikaparts.model.exchange.Exchange;
import com.devikapps.vaikaparts.model.notification.Notification;
import com.devikapps.vaikaparts.model.user.User;
import com.devikapps.vaikaparts.repository.DemandPublishedNotificationRepository;
import com.devikapps.vaikaparts.repository.UserRepository;
import com.devikapps.vaikaparts.repository.model.user.JManager;
import com.devikapps.vaikaparts.repository.model.user.JResearcher;
import com.devikapps.vaikaparts.repository.model.user.JSeller;
import com.devikapps.vaikaparts.repository.model.user.JUser;
import com.devikapps.vaikaparts.service.DemandService;
import com.devikapps.vaikaparts.service.OfferService;
import com.devikapps.vaikaparts.service.UserService;
import com.devikapps.vaikaparts.service.notification.delivery.ExternalNotificationDeliveryService;
import com.devikapps.vaikaparts.service.util.Paginator;
import com.devikapps.vaikaparts.sms.SmsSendException;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationService {

  private final List<NotificationChannel> channels;
  private final UserRepository userRepository;
  private final SellerMapper sellerMapper;
  private final ResearcherMapper researcherMapper;
  private final ManagerMapper managerMapper;
  private final DemandService demandService;
  private final OfferService offerService;
  private final DemandPublishedNotificationRepository demandPublishedNotificationRepository;
  private final Paginator paginator;
  private final UserService userService;
  private final NotificationMapper notificationMapper;
  private final NotificationMessageResolver messageResolver;
  private final ExternalNotificationDeliveryService externalNotificationDeliveryService;

  @Transactional
  public Notification createAndSendNotification(NotificationRequest request) {
    var notificationType =
        Objects.requireNonNull(request.getNotificationType(), "Notification type is required");
    if (request.getNotificationId() != null) {
      var existing = demandPublishedNotificationRepository.findById(request.getNotificationId());
      if (existing.isPresent()) return notificationMapper.toDomain(existing.get());
    }
    log.info(
        "[NOTIF-PIPELINE][NOTIFICATION] Creating notification type={} for recipient user={}",
        forJava(notificationType.toString()),
        forJava(request.getRecipientUserId()));

    var notificationRequestId = request.getNotificationRequestedId();
    if (notificationRequestId != null) {
      var existing = demandPublishedNotificationRepository.findByRequestId(notificationRequestId);
      if (existing.isPresent()) {
        log.info(
            "[NOTIF-PIPELINE][NOTIFICATION] Reusing notification for already processed request={}",
            forJava(notificationRequestId));
        return notificationMapper.toDomain(existing.get());
      }
    }

    var notification = buildNotification(request);
    sendThroughChannels(notification);

    log.info(
        "[NOTIF-PIPELINE][NOTIFICATION] Notification prepared: id={}, recipientType={}"
            + " (external sends may be waiting for commit)",
        forJava(notification.getId()),
        forJava(notification.getRecipient().getUserType().toString()));
    return notification;
  }

  @Transactional(readOnly = true)
  public Page<Notification> fetchAllNotification(Integer page, Integer size) {
    var pagination = paginator.apply(page, size);
    var currentUser = userService.getCurrentUser();
    var fPage = pagination.get("page");
    var fSize = pagination.get("size");

    var pageable = PageRequest.of(fPage, fSize);
    log.info(
        "[NOTIF-PIPELINE][NOTIFICATION] Fetching notifications for current user={} ({}) with"
            + " page={}, size={}",
        forJava(currentUser.getId()),
        currentUser.getUserType(),
        fPage,
        fSize);

    return demandPublishedNotificationRepository
        .findByRecipientIdOrderByCreatedAtDesc(currentUser.getId(), pageable)
        .map(notificationMapper::toDomain);
  }

  @Transactional(readOnly = true)
  public Notification getNotification(@NotNull @NotBlank String notificationId) {
    var currentUser = userService.getCurrentUser();
    var notification =
        demandPublishedNotificationRepository
            .findByIdAndRecipientId(notificationId, currentUser.getId())
            .orElseThrow(
                () ->
                    new ResourceNotFoundException(
                        format(
                            "No notification found with given id=%s to fetch",
                            forJava(notificationId))));

    return notificationMapper.toDomain(notification);
  }

  @Transactional
  public Notification markAsRead(@NotNull @NotBlank String notificationId) {
    log.info(
        "[NOTIF-PIPELINE][NOTIFICATION] Processing marking notification with notification id={} as"
            + " read",
        forJava(notificationId));
    var currentUser = userService.getCurrentUser();
    var notification =
        demandPublishedNotificationRepository
            .findByIdAndRecipientId(notificationId, currentUser.getId())
            .orElseThrow(
                () ->
                    new ResourceNotFoundException(
                        format(
                            "No notification found with given id=%s to mark as read",
                            forJava(notificationId))));

    log.info("[NOTIF-PIPELINE][NOTIFICATION] Notification read state : {}", notification.isRead());
    notification.setRead(true);
    notification.setReadAt(LocalDateTime.now());

    var persisted = demandPublishedNotificationRepository.save(notification);
    log.info(
        "[NOTIF-PIPELINE][NOTIFICATION] Notification read state after processing : {}",
        persisted.isRead());
    return notificationMapper.toDomain(persisted);
  }

  private Notification buildNotification(NotificationRequest request) {
    log.info(
        "[NOTIF-PIPELINE][BUILD_START] eventId={}, notificationType={}",
        forJava(request.getNotificationRequestedId()),
        request.getNotificationType());
    var jUser =
        userRepository
            .findJUserById(request.getRecipientUserId())
            .orElseThrow(
                () ->
                    new UserNotFoundException(
                        format(
                            "No user with id=%s was found",
                            forJava(request.getRecipientUserId()))));

    var recipient = mapRecipient(jUser);
    log.info(
        "[NOTIF-PIPELINE][RECIPIENT_RESOLVED] eventId={}, recipientType={}",
        forJava(request.getNotificationRequestedId()),
        recipient.getUserType());
    var resource = handleNotificationType(request, recipient.getUserType());

    return Notification.builder()
        .id(
            request.getNotificationId() == null
                ? notificationId(request.getNotificationRequestedId())
                : request.getNotificationId())
        .recipient(recipient)
        .notificationRequestedId(request.getNotificationRequestedId())
        .resource(resource)
        .message(
            messageResolver.resolve(
                request.getNotificationType(),
                recipient.getPreferredLanguage(),
                resource,
                request.getMessage()))
        .notificationType(request.getNotificationType())
        .read(false)
        .clickAction(request.getClickAction())
        .createdAt(LocalDateTime.now())
        .build();
  }

  private String notificationId(String notificationRequestId) {
    if (notificationRequestId == null) return randomUUID().toString();
    return nameUUIDFromBytes(("notification-request:" + notificationRequestId).getBytes(UTF_8))
        .toString();
  }

  private void sendThroughChannels(Notification notification) {
    // Persist IN_APP first, regardless of the user's external-channel preferences.
    boolean inAppSaved = false;
    for (var channel : channels) {
      if (channel.getChannelType() == IN_APP && channel.isEnabled()) {
        inAppSaved = sendChannel(notification, channel) || inAppSaved;
      }
    }
    if (!inAppSaved) {
      throw new IllegalStateException(
          "IN_APP notification could not be saved; external sends cancelled");
    }

    var externalChannels =
        channels.stream()
            .filter(channel -> channel.getChannelType() != IN_APP)
            .filter(channel -> isEligibleForNotification(notification, channel))
            .filter(NotificationChannel::isEnabled)
            .filter(channel -> isRequestedByRecipient(notification, channel))
            .toList();
    if (externalChannels.isEmpty()) return;

    boolean persistAll = requiresPersistentExternalDelivery(notification);
    var persistentChannels =
        externalChannels.stream()
            .filter(channel -> persistAll || channel.getChannelType() == WEB_PUSH)
            .toList();
    if (!persistentChannels.isEmpty()) {
      externalNotificationDeliveryService.enqueue(notification, persistentChannels);
    }
    var immediateChannels =
        externalChannels.stream()
            .filter(channel -> !persistAll && channel.getChannelType() != WEB_PUSH)
            .toList();
    if (immediateChannels.isEmpty()) return;

    if (TransactionSynchronizationManager.isSynchronizationActive()) {
      log.info(
          "[NOTIF-PIPELINE][EXTERNAL_WAIT_COMMIT] notificationId={}, channels={}",
          forJava(notification.getId()),
          immediateChannels.size());
      TransactionSynchronizationManager.registerSynchronization(
          new TransactionSynchronization() {
            @Override
            public void afterCommit() {
              immediateChannels.forEach(channel -> sendChannel(notification, channel));
            }
          });
    } else {
      // Supports direct callers without a Spring transaction; proxied application calls have one.
      log.warn(
          "[NOTIF-PIPELINE][EXTERNAL_NO_TRANSACTION] notificationId={} (sending immediately)",
          forJava(notification.getId()));
      immediateChannels.forEach(channel -> sendChannel(notification, channel));
    }
  }

  private boolean requiresPersistentExternalDelivery(Notification notification) {
    return (notification.getNotificationType() == NotificationType.DEMAND_PUBLISHED
            || notification.getNotificationType() == NotificationType.DEMAND_UPDATED)
        && notification.getRecipient().getUserType() == UserType.SELLER;
  }

  private boolean isEligibleForNotification(
      Notification notification, NotificationChannel channel) {
    return channel.getChannelType() != SMS
        || (notification.getNotificationType() != NotificationType.DEMAND_OUTCOME_FEEDBACK_REMINDER
            && notification.getNotificationType() != NotificationType.DEMAND_UPDATED
            && notification.getNotificationType() != NotificationType.OFFER_REJECTED);
  }

  private boolean isRequestedByRecipient(Notification notification, NotificationChannel channel) {
    if (channel.getChannelType()
        == com.devikapps.vaikaparts.model.classifier.NotificationChannelType.WEB_PUSH) return true;
    var recipient = notification.getRecipient();
    boolean requested =
        switch (channel.getChannelType()) {
          case IN_APP, WEB_PUSH -> true;
          case EMAIL -> recipient.isEmailNotificationsEnabled();
          case SMS ->
              notification.getNotificationType() == NotificationType.CONTACT_UNLOCKED
                  || recipient.isSmsNotificationsEnabled();
        };
    String address =
        switch (channel.getChannelType()) {
          case EMAIL -> recipient.getEmail();
          case SMS -> recipient.getPhoneNumber();
          case IN_APP -> "in-app";
          case WEB_PUSH -> null; // Already returned above; no email/phone address is required.
        };
    boolean hasAddress = address != null && !address.isBlank();
    if (!requested || !hasAddress) {
      log.info(
          "[NOTIF-PIPELINE][CHANNEL_SKIPPED] notificationId={}, recipientType={}, channel={},"
              + " reason={}",
          forJava(notification.getId()),
          recipient.getUserType(),
          channel.getChannelType(),
          !requested ? "USER_PREFERENCE" : "MISSING_CONTACT");
    }
    return requested && hasAddress;
  }

  private boolean sendChannel(Notification notification, NotificationChannel channel) {
    try {
      log.info(
          "[NOTIF-PIPELINE][CHANNEL_SEND] notificationId={}, recipientType={}, channel={}",
          forJava(notification.getId()),
          notification.getRecipient().getUserType(),
          channel.getChannelType());
      channel.send(notification);
      log.info(
          "[NOTIF-PIPELINE][CHANNEL_RETURNED] notificationId={}, channel={} (not delivery"
              + " confirmation)",
          forJava(notification.getId()),
          channel.getChannelType());
      return true;
    } catch (Exception e) {
      log.error(
          "[NOTIF-PIPELINE][CHANNEL_FAILED] notificationId={}, channel={}, errorType={}",
          forJava(notification.getId()),
          channel.getChannelType(),
          e.getClass().getSimpleName());
      if (e instanceof SmsSendException smsError) {
        log.error(
            "[NOTIF-PIPELINE][SMS_FAILED] notificationId={}, reason={}, httpStatus={}",
            forJava(notification.getId()),
            smsError.getReason(),
            smsError.getHttpStatus());
      }
      return false;
    }
  }

  private User mapRecipient(JUser jUser) {
    return switch (jUser.getUserType()) {
      case SELLER -> sellerMapper.toSeller((JSeller) jUser);
      case RESEARCHER -> researcherMapper.toResearcher((JResearcher) jUser);
      case MANAGER -> managerMapper.toManager((JManager) jUser);
    };
  }

  private Exchange handleNotificationType(NotificationRequest request, UserType recipientUserType) {
    var notificationType =
        Objects.requireNonNull(request.getNotificationType(), "Notification type is required");
    validateRecipientType(notificationType, recipientUserType);

    return switch (notificationType) {
      case DEMAND_PUBLISHED, DEMAND_UPDATED, DEMAND_CANCELED ->
          demandService.getDemandByIdWithoutAuthFilter(requireResourceId(request));
      case OFFER_ACCEPTED, OFFER_REJECTED, OFFER_PUBLISHED, CONTACT_UNLOCKED ->
          offerService.getOfferByIdWithoutAuthFilter(requireResourceId(request));
      case SYSTEM_ANNOUNCEMENT, DEMAND_OUTCOME_FEEDBACK_REMINDER -> null;
    };
  }

  private void validateRecipientType(
      NotificationType notificationType, UserType recipientUserType) {
    boolean supported =
        switch (notificationType) {
          case SYSTEM_ANNOUNCEMENT, DEMAND_CANCELED -> true;
          case DEMAND_OUTCOME_FEEDBACK_REMINDER -> recipientUserType == UserType.RESEARCHER;
          case OFFER_PUBLISHED -> recipientUserType == UserType.RESEARCHER;
          case DEMAND_PUBLISHED, DEMAND_UPDATED, OFFER_ACCEPTED, OFFER_REJECTED ->
              recipientUserType == UserType.SELLER || recipientUserType == UserType.MANAGER;
          case CONTACT_UNLOCKED ->
              recipientUserType == UserType.SELLER || recipientUserType == UserType.RESEARCHER;
        };

    if (!supported) {
      throw new IllegalArgumentException(
          format(
              "Notification type %s cannot be sent to user type %s",
              notificationType, recipientUserType));
    }
  }

  private String requireResourceId(NotificationRequest request) {
    if (request.getResourceId() == null || request.getResourceId().isBlank()) {
      throw new IllegalArgumentException(
          format(
              "A resource id is required for notification type %s", request.getNotificationType()));
    }
    return request.getResourceId();
  }
}
