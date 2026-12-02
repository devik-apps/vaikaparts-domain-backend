package com.devikapps.vaikaparts.service;

import static com.devikapps.vaikaparts.model.classifier.PostStatus.PUBLISHED;
import static com.devikapps.vaikaparts.model.classifier.PostStatus.SATISFIED;
import static com.devikapps.vaikaparts.model.classifier.UserStatus.ENABLED;
import static com.devikapps.vaikaparts.repository.model.exchange.CatalogPurchaseReportStatus.CONFIRMED;
import static com.devikapps.vaikaparts.repository.model.exchange.CatalogPurchaseReportStatus.DISMISSED;
import static com.devikapps.vaikaparts.repository.model.exchange.CatalogPurchaseReportStatus.PENDING;

import com.devikapps.vaikaparts.endpoint.rest.controller.model.CatalogPurchaseReportResponse;
import com.devikapps.vaikaparts.endpoint.rest.controller.model.NotificationRequest;
import com.devikapps.vaikaparts.exception.ResourceNotFoundException;
import com.devikapps.vaikaparts.model.classifier.NotificationType;
import com.devikapps.vaikaparts.repository.CatalogPurchaseReportRepository;
import com.devikapps.vaikaparts.repository.LockedCatalogItemRepository;
import com.devikapps.vaikaparts.repository.model.exchange.CatalogPurchaseReportStatus;
import com.devikapps.vaikaparts.repository.model.exchange.JCatalogItem;
import com.devikapps.vaikaparts.repository.model.exchange.JCatalogPurchaseReport;
import com.devikapps.vaikaparts.service.notification.NotificationService;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CatalogPurchaseReportService {
  private final LockedCatalogItemRepository items;
  private final CatalogPurchaseReportRepository reports;
  private final UserService users;
  private final NotificationService notifications;

  @Transactional
  public CatalogPurchaseReportResponse report(String itemId) {
    var buyer = users.getCurrentResearcher();
    var item = findItem(itemId);
    var existing = reports.findByItemIdAndBuyerId(itemId, buyer.getId());
    if (existing.isPresent()) return response(existing.get());
    if (item.getStatus() != PUBLISHED || item.getSeller().getStatus() != ENABLED) {
      throw new ResourceNotFoundException("Catalog item not found");
    }
    var report = new JCatalogPurchaseReport();
    report.setId(UUID.randomUUID().toString());
    report.setItem(item);
    report.setBuyer(buyer);
    report.setStatus(PENDING);
    report.setCreatedAt(OffsetDateTime.now());
    var saved = reports.save(report);
    var language = item.getSeller().getPreferredLanguage();
    var message =
        switch (language == null
            ? com.devikapps.vaikaparts.model.classifier.UserLanguage.FR
            : language) {
          case FR ->
              "Un acheteur indique avoir acheté une de vos pièces. Vérifiez dans Ma boutique.";
          case EN -> "A buyer says they bought one of your parts. Check My shop.";
          case MG ->
              "Misy mpividy nilaza fa nividy ny kojakojanao. Hamarino ao amin'ny fivarotanao.";
        };
    notifications.createAndSendNotification(
        NotificationRequest.builder()
            .recipientUserId(item.getSeller().getId())
            .notificationType(NotificationType.SYSTEM_ANNOUNCEMENT)
            .message(message)
            .clickAction("/dashboard/boutique")
            .notificationId(
                UUID.nameUUIDFromBytes(
                        ("catalog-sale:" + saved.getId())
                            .getBytes(java.nio.charset.StandardCharsets.UTF_8))
                    .toString())
            .build());
    return response(saved);
  }

  @Transactional
  public List<CatalogPurchaseReportResponse> list(String itemId) {
    var item = findItem(itemId);
    requireOwner(item);
    return reports.findByItemIdOrderByCreatedAtDesc(itemId).stream().map(this::response).toList();
  }

  @Transactional
  public CatalogPurchaseReportResponse decide(
      String itemId, String reportId, CatalogPurchaseReportStatus decision) {
    if (decision != CONFIRMED && decision != DISMISSED) {
      throw new IllegalArgumentException("Decision must be CONFIRMED or DISMISSED");
    }
    var item = findItem(itemId);
    requireOwner(item);
    var report =
        reports
            .findByIdAndItemId(reportId, itemId)
            .orElseThrow(() -> new ResourceNotFoundException("Purchase report not found"));
    if (report.getStatus() == decision) return response(report);
    if (report.getStatus() != PENDING) {
      throw new IllegalStateException("Purchase report has already been reviewed");
    }
    if (decision == CONFIRMED) {
      if (item.getStatus() != PUBLISHED && item.getStatus() != SATISFIED) {
        throw new IllegalStateException("Only a published item can be marked sold");
      }
      item.setStatus(SATISFIED);
      item.setUpdatedAt(OffsetDateTime.now());
      items.save(item);
    }
    report.setStatus(decision);
    return response(reports.save(report));
  }

  private JCatalogItem findItem(String id) {
    return items
        .findLocked(id)
        .orElseThrow(() -> new ResourceNotFoundException("Catalog item not found"));
  }

  private void requireOwner(JCatalogItem item) {
    var seller = users.getCurrentSeller();
    if (!seller.getId().equals(item.getSeller().getId())) {
      throw new ResourceNotFoundException("Catalog item not found");
    }
  }

  private CatalogPurchaseReportResponse response(JCatalogPurchaseReport report) {
    return new CatalogPurchaseReportResponse(
        report.getId(), report.getItem().getId(), report.getStatus(), report.getCreatedAt());
  }
}
