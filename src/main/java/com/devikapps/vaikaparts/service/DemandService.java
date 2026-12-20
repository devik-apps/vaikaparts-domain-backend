package com.devikapps.vaikaparts.service;

import static com.devikapps.vaikaparts.service.util.Paginator.PAGE_FIELD;
import static com.devikapps.vaikaparts.service.util.Paginator.SIZE_FIELD;
import static com.devikapps.vaikaparts.service.util.StatusSwitcher.updateStatus;
import static java.lang.String.format;
import static java.util.UUID.randomUUID;
import static org.owasp.encoder.Encode.forJava;

import com.devikapps.vaikaparts.endpoint.rest.controller.model.exchange.RestPart;
import com.devikapps.vaikaparts.endpoint.rest.controller.model.exchange.UpdateDemandRequest;
import com.devikapps.vaikaparts.event.model.DemandPublishedRequested;
import com.devikapps.vaikaparts.event.model.DemandUpdatedRequested;
import com.devikapps.vaikaparts.exception.ResourceNotFoundException;
import com.devikapps.vaikaparts.file.BucketComponent;
import com.devikapps.vaikaparts.mapper.exchange.DemandMapper;
import com.devikapps.vaikaparts.mapper.exchange.OfferMapper;
import com.devikapps.vaikaparts.model.classifier.PostStatus;
import com.devikapps.vaikaparts.model.classifier.UserType;
import com.devikapps.vaikaparts.model.exchange.Demand;
import com.devikapps.vaikaparts.model.exchange.Offer;
import com.devikapps.vaikaparts.model.exchange.Part;
import com.devikapps.vaikaparts.model.user.Researcher;
import com.devikapps.vaikaparts.repository.DemandPublishedRequestedRepository;
import com.devikapps.vaikaparts.repository.DemandRepository;
import com.devikapps.vaikaparts.repository.OfferRepository;
import com.devikapps.vaikaparts.repository.event.JDemandPublishedRequested;
import com.devikapps.vaikaparts.repository.model.exchange.JDemand;
import com.devikapps.vaikaparts.repository.model.exchange.JOffer;
import com.devikapps.vaikaparts.service.notification.OfferOutcomeNotificationPublisher;
import com.devikapps.vaikaparts.service.outbox.OutboxService;
import com.devikapps.vaikaparts.service.util.ImageUploader;
import com.devikapps.vaikaparts.service.util.Paginator;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.authorization.AuthorizationDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

@Slf4j
@Service
@RequiredArgsConstructor
public class DemandService {

  public static final String CREATED_AT_FIELD = "createdAt";
  private static final Duration PRESIGN_DURATION = Duration.ofDays(7);
  private static final String PARTS_BUCKET_PREFIX = "parts/";
  private final DemandRepository demandRepository;
  private final DemandMapper demandMapper;
  private final ResearcherService researcherService;
  private final UserService userService;
  private final OfferMapper offerMapper;
  private final OfferRepository offerRepository;
  private final Paginator paginator;
  private final BucketComponent bucketComponent;
  private final ImageUploader imageUploader;
  private final DemandPublishedRequestedRepository demandPublishedRequestedRepository;
  private final OutboxService outboxService;
  private final OfferOutcomeNotificationPublisher offerOutcomeNotificationPublisher;

  @Transactional
  public Demand createDemand(String description, RestPart restPart) {
    return createDemand(description, restPart, null);
  }

  @Transactional
  public Demand createDemand(String description, RestPart restPart, String creationRequestKey) {
    log.info("Creating new demand for authenticated researcher");

    var currentResearcher = researcherService.getOrCreateCurrentResearcher();
    log.debug("Authenticated researcher: {}", forJava(currentResearcher.getId()));

    if (creationRequestKey != null) {
      var existing = demandRepository.findByCreationRequestKeyWithRelations(creationRequestKey);
      if (existing.isPresent()) {
        var existingDemand = existing.get();
        if (!currentResearcher.getId().equals(existingDemand.getResearcher().getId())) {
          throw new IllegalArgumentException("Creation request key conflicts with this submission");
        }
        log.info("Returning previously created demand for request key");
        return demandMapper.toDomain(existingDemand);
      }
    }

    validateDemandCreation(description, restPart);

    var partImageBucketKeys = uploadPartImages(restPart);
    var part = buildPartFromRestPart(restPart, partImageBucketKeys);
    var demand = buildNewDemand(description, part, currentResearcher);

    var jDemand = demandMapper.toPersistence(demand);
    jDemand.setCreationRequestKey(creationRequestKey);
    jDemand.getPart().setImageBuckets(partImageBucketKeys);
    var savedJDemand = demandRepository.saveAndFlush(jDemand);

    log.info("Successfully created demand with id: {}", forJava(savedJDemand.getId()));
    return demandMapper.toDomain(savedJDemand);
  }

  @Transactional(readOnly = true)
  public Demand findCreatedDemandByRequestKey(String creationRequestKey) {
    var currentResearcher = researcherService.getCurrentResearcher();
    var jDemand =
        demandRepository.findByCreationRequestKeyWithRelations(creationRequestKey).orElse(null);
    if (jDemand == null || !currentResearcher.getId().equals(jDemand.getResearcher().getId())) {
      return null;
    }
    return demandMapper.toDomain(jDemand);
  }

  @Transactional
  public Demand updateDemand(String demandId, UpdateDemandRequest request) {
    if (request == null) throw new IllegalArgumentException("Demand update cannot be empty");

    var currentUser = userService.getCurrentUser();
    if (currentUser.getUserType() != UserType.RESEARCHER
        && currentUser.getUserType() != UserType.MANAGER) {
      throw new AuthorizationDeniedException(
          "Only the owning researcher or a manager can update a demand");
    }
    var jDemand =
        demandRepository
            .findByIdForUpdate(demandId)
            .orElseThrow(
                () ->
                    new ResourceNotFoundException(
                        format("Demand %s not found or access denied", forJava(demandId))));

    if (currentUser.getUserType() == UserType.RESEARCHER) {
      if (jDemand.getResearcher() == null
          || !currentUser.getId().equals(jDemand.getResearcher().getId())) {
        throw new ResourceNotFoundException(
            format("Demand %s not found or access denied", forJava(demandId)));
      }
    }

    var jPart = jDemand.getPart();
    var partUpdate = request.getPart();
    if (partUpdate != null && jPart == null) {
      throw new IllegalStateException("Demand has no part to update");
    }
    validateOptionalText(request.getDescription(), "Description", 1000);
    if (partUpdate != null) {
      validateOptionalText(partUpdate.getName(), "Part name", 255);
      validateOptionalText(partUpdate.getCarBrand(), "Car brand", 255);
      validateOptionalText(partUpdate.getCarModel(), "Car model", 255);
      if (partUpdate.getCarYear() != null
          && (partUpdate.getCarYear().getValue() < 1900
              || partUpdate.getCarYear().getValue() > 2100)) {
        throw new IllegalArgumentException("Car year must be between 1900 and 2100");
      }
    }

    List<MultipartFile> newImages =
        partUpdate == null || partUpdate.getImages() == null
            ? List.of()
            : partUpdate.getImages().stream().filter(image -> !image.isEmpty()).toList();
    List<String> imageKeysToRemove =
        partUpdate == null || partUpdate.getImageKeysToRemove() == null
            ? List.of()
            : partUpdate.getImageKeysToRemove().stream().distinct().toList();
    var currentImageBuckets =
        jPart == null || jPart.getImageBuckets() == null
            ? List.<String>of()
            : jPart.getImageBuckets();
    if (!currentImageBuckets.containsAll(imageKeysToRemove)) {
      throw new IllegalArgumentException("A photo to remove does not belong to this demand");
    }
    var remainingImageBuckets =
        currentImageBuckets.stream().filter(key -> !imageKeysToRemove.contains(key)).toList();
    if (remainingImageBuckets.size() + newImages.size() > 5) {
      throw new IllegalArgumentException("A demand cannot have more than 5 images");
    }
    boolean changed = false;
    if (request.getDescription() != null
        && !request.getDescription().equals(jDemand.getDescription())) {
      jDemand.setDescription(request.getDescription());
      changed = true;
    }
    if (partUpdate != null) {
      if (partUpdate.getName() != null && !partUpdate.getName().equals(jPart.getPartName())) {
        jPart.setPartName(partUpdate.getName());
        changed = true;
      }
      if (partUpdate.getCarBrand() != null
          && !partUpdate.getCarBrand().equals(jPart.getCarBrand())) {
        jPart.setCarBrand(partUpdate.getCarBrand());
        changed = true;
      }
      if (partUpdate.getCarModel() != null
          && !partUpdate.getCarModel().equals(jPart.getCarModel())) {
        jPart.setCarModel(partUpdate.getCarModel());
        changed = true;
      }
      if (partUpdate.getCarYear() != null
          && partUpdate.getCarYear().getValue() != jPart.getCarYear()) {
        jPart.setCarYear(partUpdate.getCarYear().getValue());
        changed = true;
      }
      if (partUpdate.getPartCategory() != null
          && partUpdate.getPartCategory() != jPart.getPartCategory()) {
        jPart.setPartCategory(partUpdate.getPartCategory());
        changed = true;
      }
      if (!newImages.isEmpty() || !imageKeysToRemove.isEmpty()) {
        var updatedImageBuckets = new ArrayList<>(remainingImageBuckets);
        updatedImageBuckets.addAll(uploadPartImages(newImages));
        jPart.setImageBuckets(updatedImageBuckets);
        changed = true;
      }
    }
    if (!changed) throw new IllegalArgumentException("Demand update contains no changes");

    jDemand.setUpdatedAt(LocalDateTime.now());
    var savedDemand = demandRepository.save(jDemand);
    deletePhotosAfterCommit(imageKeysToRemove, jDemand.getId());
    if (savedDemand.getStatus() == PostStatus.PUBLISHED) {
      outboxService.enqueue(
          DemandUpdatedRequested.builder()
              .id(randomUUID().toString())
              .demandId(savedDemand.getId())
              .build());
    }
    return demandMapper.toDomain(savedDemand);
  }

  private void validateOptionalText(String value, String field, int maxLength) {
    if (value != null && value.isBlank()) {
      throw new IllegalArgumentException(field + " cannot be blank");
    }
    if (value != null && value.length() > maxLength) {
      throw new IllegalArgumentException(field + " cannot exceed " + maxLength + " characters");
    }
  }

  @Transactional(readOnly = true)
  public Page<Demand> getAllDemands(Integer page, Integer size) {
    var currentUser = userService.getCurrentUser();
    var pagination = paginator.apply(page, size);
    var pageable =
        PageRequest.of(
            pagination.get(PAGE_FIELD),
            pagination.get(SIZE_FIELD),
            Sort.by(CREATED_AT_FIELD).descending());

    Page<JDemand> jDemands;
    if (currentUser.getUserType() == UserType.SELLER) {
      log.info("Fetching demands for authenticated seller : {}", currentUser.getId());
      jDemands = demandRepository.findByStatus(PostStatus.PUBLISHED, pageable);
    } else if (currentUser.getUserType() == UserType.MANAGER) {
      log.info("Fetching all demands for authenticated manager : {}", currentUser.getId());
      jDemands = demandRepository.findAllWithRelations(pageable);
    } else {
      throw new IllegalStateException(
          format("User is not a SELLER. Actual type: %s", currentUser.getUserType()));
    }
    return jDemands.map(
        jDemand -> {
          var demand = demandMapper.toDomain(jDemand);
          if (currentUser.getUserType() == UserType.SELLER) hideResearcherContact(demand);
          return demand;
        });
  }

  @Transactional(readOnly = true)
  public Page<Offer> getOffersForDemand(String demandId, Integer page, Integer size) {
    log.info("Fetching offers for demand: {}", forJava(demandId));

    var currentResearcher = researcherService.getCurrentResearcher();

    var jDemand = findDemandByIdAndResearcher(demandId, currentResearcher.getId());

    var pagination = paginator.apply(page, size);
    var pageable =
        PageRequest.of(
            pagination.get(PAGE_FIELD),
            pagination.get(SIZE_FIELD),
            Sort.by(CREATED_AT_FIELD).descending());

    Page<JOffer> jOffers = offerRepository.findByDemandId(jDemand.getId(), pageable);

    log.info("Found {} offers for demand {}", jOffers.getTotalElements(), forJava(demandId));

    return jOffers.map(offerMapper::toDomain);
  }

  @Transactional
  public Demand updateDemandStatus(String demandId, PostStatus newStatus) {
    log.info(
        "Updating demand status for demand: {} to {}",
        forJava(demandId),
        forJava(newStatus.toString()));

    var currentUser = userService.getCurrentUser();
    var jDemand =
        switch (currentUser.getUserType()) {
          case RESEARCHER ->
              findDemandByIdAndResearcher(
                  demandId, researcherService.getCurrentResearcher().getId());
          case MANAGER -> {
            userService.getCurrentManager();
            yield demandRepository
                .findByIdForUpdate(demandId)
                .orElseThrow(
                    () ->
                        new ResourceNotFoundException(
                            format("Demand %s not found", forJava(demandId))));
          }
          case SELLER ->
              throw new AuthorizationDeniedException(
                  "Only the owning researcher or a manager can update a demand status");
        };

    validateStatusTransition(jDemand.getStatus(), newStatus);

    boolean shouldNotifySellers = shouldPublishNotifications(newStatus);

    applyStatusUpdate(jDemand, newStatus);

    var updatedJDemand = demandRepository.save(jDemand);

    if (shouldNotifySellers) enqueueDemandPublishedEvent(updatedJDemand);

    log.info(
        "Successfully updated demand {} to status {}",
        forJava(demandId),
        forJava(newStatus.toString()));

    return demandMapper.toDomain(updatedJDemand);
  }

  @Transactional
  public Demand markDemandSatisfiedByResearcher(String demandId) {
    var researcher = researcherService.getCurrentResearcher();
    var demand = findDemandByIdAndResearcherForUpdate(demandId, researcher.getId());
    if (demand.getStatus() == PostStatus.SATISFIED) return demandMapper.toDomain(demand);
    if (demand.getStatus() != PostStatus.PUBLISHED) {
      throw new IllegalStateException("Only a published demand can be marked satisfied");
    }
    applyStatusUpdate(demand, PostStatus.SATISFIED);
    return demandMapper.toDomain(demandRepository.save(demand));
  }

  @Transactional
  public Offer updateOfferOutcome(String demandId, String offerId, PostStatus outcome) {
    if (outcome != PostStatus.CLOSED && outcome != PostStatus.SATISFIED) {
      throw new IllegalArgumentException("Offer outcome must be CLOSED or SATISFIED");
    }

    var currentResearcher = researcherService.getCurrentResearcher();
    var jDemand = findDemandByIdAndResearcherForUpdate(demandId, currentResearcher.getId());
    var jOffer = findOfferByIdAndDemand(offerId, jDemand.getId());

    validateOutcomeTransition(jDemand, jOffer);

    if (outcome == PostStatus.CLOSED) {
      updateStatus(jOffer, PostStatus.CLOSED);
      var closedOffer = offerRepository.save(jOffer);
      offerOutcomeNotificationPublisher.publishRejectedOffers(List.of(closedOffer));
      return offerMapper.toDomain(closedOffer);
    }

    var otherPublishedOffers =
        offerRepository.findByDemandIdAndStatus(jDemand.getId(), PostStatus.PUBLISHED).stream()
            .filter(offer -> !offer.getId().equals(jOffer.getId()))
            .toList();
    otherPublishedOffers.forEach(offer -> updateStatus(offer, PostStatus.CLOSED));
    updateStatus(jOffer, PostStatus.SATISFIED);
    updateStatus(jDemand, PostStatus.SATISFIED);

    demandRepository.save(jDemand);
    var selectedOffer = offerRepository.save(jOffer);
    var newlyClosedOffers = offerRepository.saveAll(otherPublishedOffers);
    if (!newlyClosedOffers.isEmpty()) {
      offerOutcomeNotificationPublisher.publishRejectedOffers(newlyClosedOffers);
    }
    return offerMapper.toDomain(selectedOffer);
  }

  @Transactional(readOnly = true)
  public Page<Demand> getResearcherDemandsByStatus(PostStatus status, Integer page, Integer size) {
    var pagination = paginator.apply(page, size);
    var pageable =
        PageRequest.of(
            pagination.get(PAGE_FIELD),
            pagination.get(SIZE_FIELD),
            Sort.by(CREATED_AT_FIELD).descending());

    log.info(
        "Fetching demands with status: {} for authenticated researcher",
        forJava(status.toString()));

    var currentResearcher = researcherService.getCurrentResearcher();
    var researcherId = currentResearcher.getId();

    log.debug("Retrieving demands for researcher: {}", forJava(researcherId));
    Page<JDemand> jDemands =
        demandRepository.findByResearcherIdAndStatus(researcherId, status, pageable);

    log.info(
        "Found {} demands with status {} for researcher {}",
        jDemands.getTotalElements(),
        forJava(status.toString()),
        forJava(researcherId));

    return jDemands.map(demandMapper::toDomain);
  }

  @Transactional(readOnly = true)
  public Page<Demand> getAllResearcherDemands(Integer page, Integer size) {
    var pagination = paginator.apply(page, size);
    var pageable =
        PageRequest.of(
            pagination.get(PAGE_FIELD),
            pagination.get(SIZE_FIELD),
            Sort.by(CREATED_AT_FIELD).descending());

    log.info("Fetching all demands for authenticated researcher");

    var currentResearcher = researcherService.getCurrentResearcher();
    var researcherId = currentResearcher.getId();

    Page<JDemand> jDemands =
        demandRepository.findByResearcherIdWithRelations(researcherId, pageable);

    log.info(
        "Found {} total demands for researcher {}",
        jDemands.getTotalElements(),
        forJava(researcherId));

    return jDemands.map(demandMapper::toDomain);
  }

  @Transactional(readOnly = true)
  public Demand getDemandById(String demandId) {
    log.info("Fetching demand by id: {}", forJava(demandId));

    var currentResearcher = researcherService.getCurrentResearcher();
    var jDemand = findDemandByIdAndResearcher(demandId, currentResearcher.getId());

    log.info("Successfully retrieved demand: {}", forJava(demandId));
    return demandMapper.toDomain(jDemand);
  }

  private void hideResearcherContact(Demand demand) {
    if (demand.getResearcher() == null) return;
    demand.getResearcher().setSupabaseUserId(null);
    demand.getResearcher().setName(null);
    demand.getResearcher().setEmail(null);
    demand.getResearcher().setPhoneNumber(null);
    demand.getResearcher().setProfileImgUrl(null);
  }

  @Transactional(readOnly = true)
  public Demand getDemandByIdWithoutAuthFilter(String demandId) {
    log.info("Fetching demand with id={}", forJava(demandId));
    var jDemand =
        demandRepository
            .findByIdWithRelations(demandId)
            .orElseThrow(
                () ->
                    new ResourceNotFoundException(
                        format("No demand with id=%s was found.", forJava(demandId))));

    log.info("Successfully retrieved demand with demand id={}", forJava(demandId));
    var demand = demandMapper.toDomain(jDemand);
    hideResearcherContact(demand);
    return demand;
  }

  private JDemand findDemandByIdAndResearcher(String demandId, String researcherId) {
    return demandRepository
        .findByIdWithRelations(demandId)
        .filter(demand -> demand.getResearcher().getId().equals(researcherId))
        .orElseThrow(
            () -> {
              log.error(
                  "Demand {} not found for researcher {}",
                  forJava(demandId),
                  forJava(researcherId));
              return new ResourceNotFoundException(
                  format("Demand %s not found or access denied", demandId));
            });
  }

  private JDemand findDemandByIdAndResearcherForUpdate(String demandId, String researcherId) {
    return demandRepository
        .findByIdForUpdate(demandId)
        .filter(demand -> demand.getResearcher().getId().equals(researcherId))
        .orElseThrow(
            () -> {
              log.error(
                  "Demand {} not found for researcher {}",
                  forJava(demandId),
                  forJava(researcherId));
              return new ResourceNotFoundException(
                  format("Demand %s not found or access denied", demandId));
            });
  }

  private JOffer findOfferByIdAndDemand(String offerId, String demandId) {
    return offerRepository
        .findByIdWithRelations(offerId)
        .filter(offer -> offer.getDemand().getId().equals(demandId))
        .orElseThrow(
            () ->
                new ResourceNotFoundException(
                    format(
                        "Offer %s not found for demand %s or access denied", offerId, demandId)));
  }

  private void validateOutcomeTransition(JDemand demand, JOffer offer) {
    if (demand.getStatus() != PostStatus.PUBLISHED) {
      throw new IllegalStateException(
          format("Cannot resolve an offer for demand in %s status", demand.getStatus()));
    }
    if (offer.getStatus() != PostStatus.PUBLISHED) {
      throw new IllegalStateException(
          format(
              "Offer outcome requires PUBLISHED status, current status is %s", offer.getStatus()));
    }
  }

  private void validateDemandCreation(String description, RestPart restPart) {
    if (description == null || description.isBlank()) {
      log.error("Demand description is required");
      throw new IllegalArgumentException("Description cannot be null or empty");
    }

    if (restPart == null) {
      log.error("Demand part is required");
      throw new IllegalArgumentException("Part cannot be null");
    }

    log.debug("Demand creation validation passed");
  }

  private void validateStatusTransition(PostStatus currentStatus, PostStatus newStatus) {
    if (newStatus == PostStatus.SATISFIED) {
      throw new IllegalStateException("A demand can only be satisfied through a selected offer");
    }
    if (newStatus == PostStatus.CLOSED) {
      throw new IllegalStateException("CLOSED is only a valid outcome for offers");
    }
    if (currentStatus == newStatus) {
      log.warn("Attempt to update demand to same status: {}", forJava(currentStatus.toString()));
      throw new IllegalStateException(format("Demand is already in %s status", currentStatus));
    }

    if (currentStatus == PostStatus.CANCELED) {
      log.error("Cannot update status of canceled demand");
      throw new IllegalStateException("Cannot update status of a canceled demand");
    }
    if (isResolved(currentStatus)) {
      log.error("Cannot update status of terminal demand");
      throw new IllegalStateException("Cannot update status of a terminal demand");
    }

    if (currentStatus == PostStatus.SUSPENDED && newStatus != PostStatus.PUBLISHED) {
      log.error("Suspended demand can only be published");
      throw new IllegalStateException("Suspended demand can only transition to PUBLISHED status");
    }

    log.debug(
        "Status transition validated: {} -> {}",
        forJava(currentStatus.toString()),
        forJava(newStatus.toString()));
  }

  private boolean isResolved(PostStatus status) {
    return status == PostStatus.CLOSED || status == PostStatus.SATISFIED;
  }

  private boolean shouldPublishNotifications(PostStatus newStatus) {
    return newStatus == PostStatus.PUBLISHED;
  }

  private void enqueueDemandPublishedEvent(JDemand jDemand) {
    var event =
        DemandPublishedRequested.builder()
            .id(randomUUID().toString())
            .demandId(jDemand.getId())
            .build();
    var now = LocalDateTime.now();

    demandPublishedRequestedRepository.save(
        JDemandPublishedRequested.builder()
            .id(event.getId())
            .demand(jDemand)
            .status(com.devikapps.vaikaparts.model.classifier.ProcessStatus.PENDING)
            .attemptNb(0)
            .totalSellersToNotify(0)
            .notificationsSentCount(0)
            .createdAt(now)
            .updatedAt(now)
            .build());
    outboxService.enqueue(event);

    log.info(
        "[NOTIF-PIPELINE][DEMAND] Publication requested: eventId={}, demandId={}",
        forJava(event.getId()),
        forJava(jDemand.getId()));
    log.info(
        "[NOTIF-PIPELINE][DEMAND] Event persisted to outbox: eventId={}, demandId={}",
        forJava(event.getId()),
        forJava(jDemand.getId()));
  }

  @SneakyThrows
  private List<String> uploadPartImages(RestPart restPart) {
    return imageUploader.apply(restPart.images(), PARTS_BUCKET_PREFIX);
  }

  private List<String> uploadPartImages(List<MultipartFile> images) {
    return imageUploader.apply(images, PARTS_BUCKET_PREFIX);
  }

  private void deletePhotosAfterCommit(List<String> imageKeys, String demandId) {
    if (imageKeys.isEmpty()) return;
    TransactionSynchronizationManager.registerSynchronization(
        new TransactionSynchronization() {
          @Override
          public void afterCommit() {
            for (String imageKey : imageKeys) {
              try {
                bucketComponent.delete(imageKey);
              } catch (Exception e) {
                log.warn(
                    "Failed to delete removed photo from demand {} after database update",
                    forJava(demandId),
                    e);
              }
            }
          }
        });
  }

  private Part buildPartFromRestPart(RestPart restPart, List<String> imageBucketKeys) {
    var imageUrls =
        imageBucketKeys.stream()
            .map(key -> bucketComponent.presign(key, PRESIGN_DURATION))
            .toList();

    return Part.builder()
        .id(randomUUID().toString())
        .name(restPart.name())
        .carBrand(restPart.carBrand())
        .carModel(restPart.carModel())
        .carYear(restPart.carYear())
        .imageUrls(imageUrls)
        .partCategory(restPart.partCategory())
        .build();
  }

  private Demand buildNewDemand(String description, Part part, Researcher researcher) {
    var now = LocalDateTime.now();

    return Demand.builder()
        .id(randomUUID().toString())
        .description(description)
        .attachedPhotosUrls(new ArrayList<>())
        .part(part)
        .researcher(researcher)
        .status(PostStatus.DRAFT)
        .createdAt(now)
        .updatedAt(now)
        .build();
  }

  private void applyStatusUpdate(JDemand jDemand, PostStatus newStatus) {
    updateStatus(jDemand, newStatus);
  }
}
