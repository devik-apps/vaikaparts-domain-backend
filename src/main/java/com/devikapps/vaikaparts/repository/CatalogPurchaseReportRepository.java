package com.devikapps.vaikaparts.repository;

import com.devikapps.vaikaparts.repository.model.exchange.JCatalogPurchaseReport;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CatalogPurchaseReportRepository
    extends JpaRepository<JCatalogPurchaseReport, String> {
  Optional<JCatalogPurchaseReport> findByItemIdAndBuyerId(String itemId, String buyerId);

  List<JCatalogPurchaseReport> findByItemIdOrderByCreatedAtDesc(String itemId);

  Optional<JCatalogPurchaseReport> findByIdAndItemId(String id, String itemId);
}
