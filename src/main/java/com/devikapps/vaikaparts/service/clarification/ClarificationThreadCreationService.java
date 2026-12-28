package com.devikapps.vaikaparts.service.clarification;

import static java.lang.String.format;
import static java.util.UUID.randomUUID;

import com.devikapps.vaikaparts.repository.ClarificationThreadRepository;
import com.devikapps.vaikaparts.repository.DemandRepository;
import com.devikapps.vaikaparts.repository.model.clarification.JClarificationThread;
import com.devikapps.vaikaparts.repository.model.exchange.JOffer;
import jakarta.persistence.EntityNotFoundException;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Creates clarification threads in an independent transaction so a unique-key race can recover. */
@Service
@RequiredArgsConstructor
public class ClarificationThreadCreationService {

  private final ClarificationThreadRepository threadRepository;
  private final DemandRepository demandRepository;

  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public JClarificationThread findOrCreate(JOffer offer) {
    var demandId = offer.getDemand().getId();
    demandRepository
        .findByIdForUpdate(demandId)
        .orElseThrow(() -> new EntityNotFoundException(format("Demand %s not found", demandId)));

    var existing = threadRepository.findByDemandIdAndSellerId(demandId, offer.getSeller().getId());
    if (existing.isPresent()) {
      var thread = existing.get();
      if (thread.getOffer() == null) {
        thread.setOffer(offer);
        thread = threadRepository.save(thread);
      }
      return thread;
    }

    return threadRepository.saveAndFlush(
        JClarificationThread.builder()
            .id(randomUUID().toString())
            .demand(offer.getDemand())
            .seller(offer.getSeller())
            .researcher(offer.getDemand().getResearcher())
            .offer(offer)
            .createdAt(LocalDateTime.now())
            .updatedAt(LocalDateTime.now())
            .build());
  }

  @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
  public JClarificationThread findExisting(String demandId, String sellerId) {
    return threadRepository
        .findByDemandIdAndSellerId(demandId, sellerId)
        .orElseThrow(
            () ->
                new EntityNotFoundException(
                    format("Clarification thread for demand %s and seller %s not found", demandId, sellerId)));
  }
}
