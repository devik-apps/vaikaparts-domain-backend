package com.devikapps.vaikaparts.repository.model.exchange;

import com.devikapps.vaikaparts.repository.model.user.JResearcher;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "demand_outcome_feedback")
@Getter
@Setter
public class JDemandOutcomeFeedback {
  @Id private String id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "demand_id", nullable = false, unique = true)
  private JDemand demand;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "researcher_id", nullable = false)
  private JResearcher researcher;

  private Boolean found;

  @Column(name = "helped_by_vaikaparts")
  private Boolean helpedByVaikaparts;

  @Column(name = "reminder_scheduled_at")
  private LocalDateTime reminderScheduledAt;

  @Column(name = "reminder_delivered_at")
  private LocalDateTime reminderDeliveredAt;
}
