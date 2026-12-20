package com.devikapps.vaikaparts.repository;

import com.devikapps.vaikaparts.repository.model.exchange.JDemandOutcomeFeedback;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DemandOutcomeFeedbackRepository
    extends JpaRepository<JDemandOutcomeFeedback, String> {
  Optional<JDemandOutcomeFeedback> findByDemandId(String demandId);

  Optional<JDemandOutcomeFeedback> findByDemandIdAndResearcherId(
      String demandId, String researcherId);

  @Query(
      """
      SELECT feedback FROM JDemandOutcomeFeedback feedback
      WHERE feedback.researcher.id = :researcherId
        AND (feedback.found IS NULL OR (feedback.found = true AND feedback.helpedByVaikaparts IS NULL))
      ORDER BY feedback.reminderScheduledAt ASC
      """)
  List<JDemandOutcomeFeedback> findPendingForResearcher(
      @Param("researcherId") String researcherId);

  List<JDemandOutcomeFeedback>
      findByReminderScheduledAtLessThanEqualAndReminderDeliveredAtIsNullAndFoundIsNull(
          LocalDateTime now);
}
