package com.devikapps.vaikaparts.service;

import static com.devikapps.vaikaparts.model.classifier.NotificationType.DEMAND_OUTCOME_FEEDBACK_REMINDER;
import static java.util.UUID.randomUUID;

import com.devikapps.vaikaparts.endpoint.rest.controller.model.NotificationRequest;
import com.devikapps.vaikaparts.repository.DemandOutcomeFeedbackRepository;
import com.devikapps.vaikaparts.repository.model.exchange.JContactUnlock;
import com.devikapps.vaikaparts.repository.model.exchange.JDemandOutcomeFeedback;
import com.devikapps.vaikaparts.service.notification.NotificationService;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class DemandOutcomeFeedbackReminderService {
  private final DemandOutcomeFeedbackRepository repository;
  private final NotificationService notificationService;

  @Value("${vaikaparts.demand-outcome-feedback.reminder-delay-hours:24}")
  private long reminderDelayHours;

  @Transactional
  public void scheduleAfterFirstReleasedContact(JContactUnlock unlock) {
    var demand = unlock.getOffer().getDemand();
    if (repository.findByDemandId(demand.getId()).isPresent()) {
      return;
    }
    var feedback = new JDemandOutcomeFeedback();
    feedback.setId(randomUUID().toString());
    feedback.setDemand(demand);
    feedback.setResearcher(unlock.getBuyer());
    feedback.setReminderScheduledAt(
        LocalDateTime.now().plusHours(Math.max(0, reminderDelayHours)));
    repository.save(feedback);
  }

  @Scheduled(fixedDelayString = "${vaikaparts.demand-outcome-feedback.worker-delay-ms:60000}")
  @Transactional
  public void deliverDueReminders() {
    var now = LocalDateTime.now();
    for (var feedback :
        repository.findByReminderScheduledAtLessThanEqualAndReminderDeliveredAtIsNullAndFoundIsNull(
            now)) {
      var demand = feedback.getDemand();
      try {
        notificationService.createAndSendNotification(
            NotificationRequest.builder()
                .recipientUserId(feedback.getResearcher().getId())
                .resourceId(demand.getId())
                .notificationType(DEMAND_OUTCOME_FEEDBACK_REMINDER)
                .message("Avez-vous trouvé votre " + demand.getPart().getPartName() + " ?")
                .clickAction("/researcher/demands/" + demand.getId() + "/outcome-feedback")
                .notificationId("demand-outcome-feedback:" + feedback.getId())
                .build());
        feedback.setReminderDeliveredAt(now);
        repository.save(feedback);
      } catch (RuntimeException exception) {
        log.warn("Could not queue outcome reminder for demand {}", demand.getId(), exception);
      }
    }
  }
}
