package com.devikapps.vaikaparts.repository.model.exchange;

import com.devikapps.vaikaparts.repository.model.user.JResearcher;
import jakarta.persistence.*;
import java.time.OffsetDateTime;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "catalog_purchase_reports")
@Getter
@Setter
public class JCatalogPurchaseReport {
  @Id private String id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "item_id", nullable = false)
  private JCatalogItem item;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "buyer_id", nullable = false)
  private JResearcher buyer;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  private CatalogPurchaseReportStatus status;

  @Column(name = "created_at", nullable = false)
  private OffsetDateTime createdAt;
}
