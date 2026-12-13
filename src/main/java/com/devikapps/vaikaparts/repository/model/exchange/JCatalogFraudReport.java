package com.devikapps.vaikaparts.repository.model.exchange;

import com.devikapps.vaikaparts.repository.model.user.JResearcher;
import jakarta.persistence.*;
import java.time.OffsetDateTime;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "catalog_fraud_reports")
@Getter
@Setter
public class JCatalogFraudReport {
  @Id private String id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "item_id", nullable = false)
  private JCatalogItem item;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "reporter_id", nullable = false)
  private JResearcher reporter;

  @Column(nullable = false, length = 1000)
  private String reason;

  @Column(name = "created_at", nullable = false)
  private OffsetDateTime createdAt;
}
