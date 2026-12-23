package com.devikapps.vaikaparts.service;

import static com.devikapps.vaikaparts.model.classifier.ContactUnlockCategory.FREE;
import static com.devikapps.vaikaparts.model.classifier.ContactUnlockCategory.MANUAL;
import static com.devikapps.vaikaparts.model.classifier.ContactUnlockCategory.MANUAL_PROVIDER;

import com.devikapps.vaikaparts.endpoint.rest.controller.model.AdminContactUnlockResponse;
import com.devikapps.vaikaparts.endpoint.rest.controller.model.AdminContactUnlockStatsResponse;
import com.devikapps.vaikaparts.model.classifier.ContactUnlockCategory;
import com.devikapps.vaikaparts.model.classifier.ContactUnlockStatus;
import com.devikapps.vaikaparts.repository.ContactUnlockRepository;
import com.devikapps.vaikaparts.repository.model.exchange.JContactUnlock;
import com.devikapps.vaikaparts.repository.model.exchange.JOffer;
import com.devikapps.vaikaparts.repository.model.exchange.JPartInfo;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminContactUnlockService {

  private static final int DEFAULT_PAGE = 0;
  private static final int DEFAULT_SIZE = 20;
  private static final int MAX_SIZE = 100;

  private final ContactUnlockRepository repository;
  private final UserService userService;
  private final BigDecimal manualPrice;

  public AdminContactUnlockService(
      ContactUnlockRepository repository,
      UserService userService,
      @Value("${contact-unlock.price-mga}") BigDecimal manualPrice) {
    this.repository = repository;
    this.userService = userService;
    this.manualPrice = manualPrice;
  }

  @Transactional(readOnly = true)
  public Page<AdminContactUnlockResponse> list(
      Integer page,
      Integer size,
      ContactUnlockCategory category,
      ContactUnlockStatus status,
      String provider,
      String q,
      OffsetDateTime from,
      OffsetDateTime to) {
    userService.getCurrentManager();
    var normalizedPage = page == null ? DEFAULT_PAGE : page;
    var normalizedSize = size == null ? DEFAULT_SIZE : size;
    if (normalizedPage < 0) throw new IllegalArgumentException("Page cannot be negative");
    if (normalizedSize < 1 || normalizedSize > MAX_SIZE)
      throw new IllegalArgumentException("Size must be between 1 and " + MAX_SIZE);
    if (from != null && to != null && from.isAfter(to))
      throw new IllegalArgumentException("'from' must not be after 'to'");

    Specification<JContactUnlock> spec =
        (root, query, cb) -> {
          var filters = new ArrayList<Predicate>();
          if (category != null) filters.add(categoryPredicate(root, cb, category));
          if (status != null) filters.add(cb.equal(root.get("status"), status));
          if (provider != null && !provider.isBlank())
            filters.add(cb.equal(root.get("provider"), provider.trim()));
          if (from != null) filters.add(cb.greaterThanOrEqualTo(root.get("createdAt"), from));
          if (to != null) filters.add(cb.lessThanOrEqualTo(root.get("createdAt"), to));
          if (q != null && !q.isBlank()) {
            var pattern =
                "%"
                    + q.trim()
                        .toLowerCase(Locale.ROOT)
                        .replace("!", "!!")
                        .replace("%", "!%")
                        .replace("_", "!_")
                    + "%";
            var buyer = root.join("buyer", JoinType.INNER);
            var seller = root.join("seller", JoinType.INNER);
            var offer = root.join("offer", JoinType.INNER);
            var partInfo = offer.join("partInfo", JoinType.LEFT);
            filters.add(
                cb.or(
                    cb.like(cb.lower(buyer.get("name")), pattern, '!'),
                    cb.like(cb.lower(buyer.get("phoneNumber")), pattern, '!'),
                    cb.like(cb.lower(seller.get("name")), pattern, '!'),
                    cb.like(cb.lower(partInfo.get("partName")), pattern, '!'),
                    cb.like(cb.lower(root.get("unlockRequestId")), pattern, '!'),
                    cb.like(cb.lower(root.get("manualPaymentReference")), pattern, '!')));
          }
          return cb.and(filters.toArray(Predicate[]::new));
        };
    var pageable =
        PageRequest.of(
            normalizedPage,
            normalizedSize,
            Sort.by(Sort.Order.desc("createdAt"), Sort.Order.asc("unlockRequestId")));
    return repository.findAll(spec, pageable).map(this::toResponse);
  }

  @Transactional(readOnly = true)
  public AdminContactUnlockStatsResponse stats() {
    userService.getCurrentManager();
    long releasedManual = 0;
    long releasedPaid = 0;
    long releasedFree = 0;
    long pendingManualReview = 0;
    long pendingPayment = 0;
    long failed = 0;
    long expired = 0;
    long total = 0;
    for (var row : repository.countGroupedByProviderAndStatus()) {
      var category = ContactUnlockCategory.fromProvider(row.getProvider());
      var count = row.getTotal();
      total += count;
      switch (row.getStatus()) {
        case RELEASED -> {
          if (category == MANUAL) releasedManual += count;
          else if (category == FREE) releasedFree += count;
          else releasedPaid += count;
        }
        case PENDING_MANUAL_REVIEW -> {
          if (category == MANUAL) pendingManualReview += count;
        }
        case PENDING -> pendingPayment += count;
        case FAILED -> failed += count;
        case EXPIRED -> expired += count;
      }
    }
    return new AdminContactUnlockStatsResponse(
        releasedManual + releasedPaid + releasedFree,
        releasedManual,
        releasedPaid,
        releasedFree,
        pendingManualReview,
        pendingPayment,
        failed,
        expired,
        total);
  }

  private Predicate categoryPredicate(
      jakarta.persistence.criteria.Root<JContactUnlock> root,
      jakarta.persistence.criteria.CriteriaBuilder cb,
      ContactUnlockCategory category) {
    return switch (category) {
      case MANUAL -> cb.equal(root.get("provider"), MANUAL_PROVIDER);
      case FREE -> cb.equal(root.get("provider"), ContactUnlockCategory.FREE_PROVIDER);
      case PAID ->
          cb.not(root.get("provider").in(MANUAL_PROVIDER, ContactUnlockCategory.FREE_PROVIDER));
    };
  }

  private AdminContactUnlockResponse toResponse(JContactUnlock unlock) {
    var category = ContactUnlockCategory.fromProvider(unlock.getProvider());
    JOffer offer = unlock.getOffer();
    JPartInfo partInfo = offer == null ? null : offer.getPartInfo();
    return new AdminContactUnlockResponse(
        unlock.getUnlockRequestId(),
        unlock.getProvider(),
        category,
        unlock.getStatus(),
        unlock.getPaymentMethod(),
        unlock.getPaymentPhoneNumber(),
        unlock.getPaymentAmount(),
        unlock.getPaymentFee(),
        unlock.getTotalAmount(),
        amountDue(unlock, category),
        unlock.getManualPaymentReference(),
        unlock.getPaymentId(),
        unlock.getReviewNote(),
        unlock.getCreatedAt(),
        unlock.getPaidAt(),
        unlock.getReleasedAt(),
        unlock.getReviewedAt(),
        unlock.getReviewedBy(),
        offer == null ? null : offer.getId(),
        partInfo == null ? null : partInfo.getPartName(),
        partInfo == null ? null : partInfo.getPrice(),
        unlock.getBuyer() == null ? null : unlock.getBuyer().getId(),
        unlock.getBuyer() == null ? null : unlock.getBuyer().getName(),
        unlock.getBuyer() == null ? null : unlock.getBuyer().getPhoneNumber(),
        unlock.getSeller() == null ? null : unlock.getSeller().getId(),
        unlock.getSeller() == null ? null : unlock.getSeller().getName());
  }

  private BigDecimal amountDue(JContactUnlock unlock, ContactUnlockCategory category) {
    return switch (category) {
      case MANUAL -> manualPrice;
      case PAID -> unlock.getPaymentAmount();
      case FREE -> BigDecimal.ZERO;
    };
  }
}
