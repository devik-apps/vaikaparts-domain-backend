package com.devikapps.vaikaparts.service;

import static com.devikapps.vaikaparts.model.classifier.PostStatus.PUBLISHED;
import static com.devikapps.vaikaparts.model.classifier.UserStatus.ENABLED;

import com.devikapps.vaikaparts.endpoint.rest.controller.model.CatalogFraudReportResponse;
import com.devikapps.vaikaparts.exception.ResourceNotFoundException;
import com.devikapps.vaikaparts.repository.CatalogFraudReportRepository;
import com.devikapps.vaikaparts.repository.LockedCatalogItemRepository;
import com.devikapps.vaikaparts.repository.model.exchange.JCatalogFraudReport;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CatalogFraudReportService {
  private final LockedCatalogItemRepository items;
  private final CatalogFraudReportRepository reports;
  private final UserService users;

  @Transactional
  public void report(String itemId, String reason) {
    var reporter = users.getCurrentResearcher();
    var trimmed = reason == null ? "" : reason.strip();
    if (trimmed.isEmpty() || trimmed.codePointCount(0, trimmed.length()) > 1000) {
      throw new IllegalArgumentException("Reason must contain 1 to 1000 characters");
    }
    var item =
        items
            .findLocked(itemId)
            .filter(i -> i.getStatus() == PUBLISHED && i.getSeller().getStatus() == ENABLED)
            .orElseThrow(() -> new ResourceNotFoundException("Catalog item not found"));
    var report = new JCatalogFraudReport();
    report.setId(UUID.randomUUID().toString());
    report.setItem(item);
    report.setReporter(reporter);
    report.setReason(trimmed);
    report.setCreatedAt(OffsetDateTime.now());
    reports.saveAndFlush(report);
  }

  @Transactional(readOnly = true)
  public List<CatalogFraudReportResponse> list(String itemId) {
    users.getCurrentManager();
    if (!items.existsById(itemId)) throw new ResourceNotFoundException("Catalog item not found");
    return reports.findByItemIdOrderByCreatedAtDesc(itemId).stream()
        .map(r -> new CatalogFraudReportResponse(r.getId(), r.getReason(), r.getCreatedAt()))
        .toList();
  }
}
