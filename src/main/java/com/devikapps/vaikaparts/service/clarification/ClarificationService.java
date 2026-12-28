package com.devikapps.vaikaparts.service.clarification;

import static java.lang.String.format;
import static java.util.UUID.randomUUID;

import com.devikapps.vaikaparts.endpoint.rest.controller.model.clarification.ClarificationMessagePageResponse;
import com.devikapps.vaikaparts.endpoint.rest.controller.model.clarification.ClarificationMessageRequest;
import com.devikapps.vaikaparts.endpoint.rest.controller.model.clarification.ClarificationMessageResponse;
import com.devikapps.vaikaparts.endpoint.rest.controller.model.clarification.ClarificationThreadPageResponse;
import com.devikapps.vaikaparts.endpoint.rest.controller.model.clarification.ClarificationThreadResponse;
import com.devikapps.vaikaparts.endpoint.rest.controller.model.clarification.ClarificationThreadWithMessageResponse;
import com.devikapps.vaikaparts.model.classifier.PostStatus;
import com.devikapps.vaikaparts.model.classifier.UserType;
import com.devikapps.vaikaparts.repository.ClarificationMessageRepository;
import com.devikapps.vaikaparts.repository.ClarificationThreadRepository;
import com.devikapps.vaikaparts.repository.DemandRepository;
import com.devikapps.vaikaparts.repository.OfferRepository;
import com.devikapps.vaikaparts.repository.model.clarification.JClarificationMessage;
import com.devikapps.vaikaparts.repository.model.clarification.JClarificationThread;
import com.devikapps.vaikaparts.repository.model.exchange.JDemand;
import com.devikapps.vaikaparts.repository.model.exchange.JOffer;
import com.devikapps.vaikaparts.repository.model.user.JUser;
import com.devikapps.vaikaparts.service.UserService;
import jakarta.persistence.EntityNotFoundException;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.authorization.AuthorizationDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ClarificationService {

  private final ClarificationThreadRepository threadRepository;
  private final ClarificationMessageRepository messageRepository;
  private final DemandRepository demandRepository;
  private final OfferRepository offerRepository;
  private final UserService userService;
  private final ClarificationMessageValidator validator;
  private ClarificationThreadCreationService threadCreationService;

  @Autowired
  void setThreadCreationService(ClarificationThreadCreationService threadCreationService) {
    this.threadCreationService = threadCreationService;
  }

  @Transactional(readOnly = true)
  public ClarificationThreadPageResponse listThreads(Integer page, Integer size) {
    var user = userService.getCurrentUser();
    var pageable = pageable(page, size, Sort.by("updatedAt").descending());
    var threads =
        threadRepository.findBySellerIdOrResearcherIdOrderByUpdatedAtDesc(
            user.getId(), user.getId(), pageable);
    return new ClarificationThreadPageResponse(
        threads.map(this::toThreadResponse).getContent(),
        threads.getTotalElements(),
        threads.getTotalPages(),
        threads.getNumber(),
        threads.getSize());
  }

  @Transactional(readOnly = true)
  public ClarificationMessagePageResponse listMessages(
      String threadId, Integer page, Integer size) {
    var user = userService.getCurrentUser();
    var thread = findThread(threadId);
    assertParticipant(thread, user);
    var messages =
        messageRepository.findByThreadIdOrderByCreatedAtAsc(
            threadId, pageable(page, size, Sort.by("createdAt").ascending()));
    return new ClarificationMessagePageResponse(
        messages.map(this::toMessageResponse).getContent(),
        messages.getTotalElements(),
        messages.getTotalPages(),
        messages.getNumber(),
        messages.getSize());
  }

  @Transactional
  public ClarificationThreadWithMessageResponse createFromDemand(
      String demandId, ClarificationMessageRequest request) {
    var user = currentUserOfType(UserType.SELLER);

    // Serializing on the demand row makes the application-level lookup/create atomic even when
    // two requests race before the database unique constraint is reached.
    demandRepository
        .findByIdForUpdate(demandId)
        .orElseThrow(() -> new EntityNotFoundException(format("Demand %s not found", demandId)));
    var demand =
        demandRepository
            .findByIdWithRelations(demandId)
            .orElseThrow(
                () -> new EntityNotFoundException(format("Demand %s not found", demandId)));
    assertDemandActive(demand);
    validator.validate(request);
    var thread = threadRepository.findByDemandIdAndSellerId(demandId, user.getId()).orElse(null);
    if (thread == null) {
      thread =
          threadRepository.save(
              JClarificationThread.builder()
                  .id(randomUUID().toString())
                  .demand(demand)
                  .seller((com.devikapps.vaikaparts.repository.model.user.JSeller) user)
                  .researcher(demand.getResearcher())
                  .createdAt(LocalDateTime.now())
                  .updatedAt(LocalDateTime.now())
                  .build());
    }
    var message = addMessage(thread, user, request);
    return new ClarificationThreadWithMessageResponse(
        toThreadResponse(thread), toMessageResponse(message));
  }

  @Transactional
  public ClarificationThreadWithMessageResponse createFromOffer(
      String offerId, ClarificationMessageRequest request) {
    var user = currentUserOfType(UserType.RESEARCHER);
    var offer =
        offerRepository
            .findByIdWithRelations(offerId)
            .orElseThrow(() -> new EntityNotFoundException(format("Offer %s not found", offerId)));
    if (!offer.getDemand().getResearcher().getId().equals(user.getId())) {
      throw new AuthorizationDeniedException(
          "Only the researcher who owns the demand can initiate clarification");
    }
    assertDemandActive(offer.getDemand());
    assertOfferActive(offer);
    validator.validate(request);
    var createdThread = findOrCreateOfferThread(offer);
    var thread =
        threadRepository
            .findByIdWithResponseRelations(createdThread.getId())
            .orElseThrow(
                () ->
                    new EntityNotFoundException(
                        format("Clarification thread %s not found", createdThread.getId())));
    var message = addMessage(thread, user, request);
    return new ClarificationThreadWithMessageResponse(
        toThreadResponse(thread), toMessageResponse(message));
  }

  @Transactional
  public ClarificationMessageResponse addMessage(
      String threadId, ClarificationMessageRequest request) {
    var user = userService.getCurrentUser();
    var thread = findThread(threadId);
    assertParticipant(thread, user);
    assertDemandActive(thread.getDemand());
    if (user.getUserType() == UserType.RESEARCHER) {
      if (thread.getOffer() == null) {
        throw new ClarificationClosedException(
            "An active offer is required for researcher messages");
      }
      assertOfferActive(thread.getOffer());
    }
    validator.validate(request);
    return toMessageResponse(addMessage(thread, user, request));
  }

  private JClarificationThread findOrCreateOfferThread(JOffer offer) {
    try {
      return threadCreationService().findOrCreate(offer);
    } catch (DataIntegrityViolationException concurrentCreate) {
      // The REQUIRES_NEW creation transaction has rolled back before this catch block runs, so
      // this recovery query is not executed against a rollback-only EntityManager.
      try {
        return threadCreationService()
            .findExisting(offer.getDemand().getId(), offer.getSeller().getId());
      } catch (EntityNotFoundException missingWinner) {
        throw concurrentCreate;
      }
    }
  }

  private ClarificationThreadCreationService threadCreationService() {
    if (threadCreationService == null) {
      // Unit callers that construct this service directly do not have Spring's transactional
      // proxy; production always receives the proxied bean through the setter above.
      threadCreationService =
          new ClarificationThreadCreationService(threadRepository, demandRepository);
    }
    return threadCreationService;
  }

  private JClarificationMessage addMessage(
      JClarificationThread thread, JUser user, ClarificationMessageRequest request) {
    var now = LocalDateTime.now();
    thread.setUpdatedAt(now);
    threadRepository.save(thread);
    return messageRepository.saveAndFlush(
        JClarificationMessage.builder()
            .id(randomUUID().toString())
            .thread(thread)
            .sender(user)
            .topic(request.topic())
            .body(request.body())
            .createdAt(now)
            .build());
  }

  private JClarificationThread findThread(String threadId) {
    return threadRepository
        .findById(threadId)
        .orElseThrow(
            () ->
                new EntityNotFoundException(format("Clarification thread %s not found", threadId)));
  }

  private JUser currentUserOfType(UserType type) {
    var user = userService.getCurrentUser();
    if (user.getUserType() != type) {
      throw new AuthorizationDeniedException(
          "Only a " + type + " can use this clarification endpoint");
    }
    return user;
  }

  private void assertParticipant(JClarificationThread thread, JUser user) {
    boolean isSeller =
        user.getUserType() == UserType.SELLER && thread.getSeller().getId().equals(user.getId());
    boolean isResearcher =
        user.getUserType() == UserType.RESEARCHER
            && thread.getResearcher().getId().equals(user.getId());
    if (!isSeller && !isResearcher) {
      throw new AuthorizationDeniedException(
          "User is not a participant in this clarification thread");
    }
  }

  private void assertDemandActive(JDemand demand) {
    if (demand.getStatus() != PostStatus.PUBLISHED) {
      throw new ClarificationClosedException("Demand is not open");
    }
  }

  private void assertOfferActive(JOffer offer) {
    if (offer.getStatus() != PostStatus.PUBLISHED) {
      throw new ClarificationClosedException("Offer is not active");
    }
  }

  private PageRequest pageable(Integer page, Integer size, Sort sort) {
    int currentPage = page == null ? 0 : page;
    int pageSize = size == null ? 10 : size;
    if (currentPage < 0 || pageSize < 1 || pageSize > 500) {
      throw new IllegalArgumentException("Invalid pagination parameters");
    }
    return PageRequest.of(currentPage, pageSize, sort);
  }

  private ClarificationThreadResponse toThreadResponse(JClarificationThread thread) {
    var part = thread.getDemand().getPart();
    String partPhoto =
        part == null || part.getImageBuckets() == null || part.getImageBuckets().isEmpty()
            ? null
            : part.getImageBuckets().get(0);
    return new ClarificationThreadResponse(
        thread.getId(),
        thread.getDemand().getId(),
        thread.getOffer() == null ? null : thread.getOffer().getId(),
        thread.getSeller().getId(),
        thread.getSeller().getName(),
        thread.getResearcher().getId(),
        thread.getResearcher().getName(),
        part == null ? null : part.getPartName(),
        partPhoto,
        thread.getCreatedAt(),
        thread.getUpdatedAt());
  }

  private ClarificationMessageResponse toMessageResponse(JClarificationMessage message) {
    return new ClarificationMessageResponse(
        message.getId(),
        message.getThread().getId(),
        message.getTopic(),
        message.getBody(),
        message.getSender().getId(),
        message.getSender().getName(),
        message.getCreatedAt());
  }
}
