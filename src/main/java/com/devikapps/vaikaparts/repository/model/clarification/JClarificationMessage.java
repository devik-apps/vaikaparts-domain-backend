package com.devikapps.vaikaparts.repository.model.clarification;

import com.devikapps.vaikaparts.model.clarification.ClarificationTopic;
import com.devikapps.vaikaparts.repository.model.user.JUser;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "clarification_messages")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JClarificationMessage {
  @Id private String id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "thread_id", nullable = false)
  private JClarificationThread thread;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "sender_id", nullable = false)
  private JUser sender;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 32)
  private ClarificationTopic topic;

  @Column(nullable = false, length = 500)
  private String body;

  @Column(name = "created_at", nullable = false)
  private LocalDateTime createdAt;
}
