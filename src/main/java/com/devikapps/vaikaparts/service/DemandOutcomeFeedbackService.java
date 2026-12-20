package com.devikapps.vaikaparts.service;

import static com.devikapps.vaikaparts.model.classifier.ContactUnlockStatus.RELEASED;

import com.devikapps.vaikaparts.endpoint.rest.controller.model.DemandOutcomeFeedbackResponse;
import com.devikapps.vaikaparts.exception.ResourceNotFoundException;
import com.devikapps.vaikaparts.mapper.exchange.PartMapper;
import com.devikapps.vaikaparts.repository.ContactUnlockRepository;
import com.devikapps.vaikaparts.repository.DemandOutcomeFeedbackRepository;
import com.devikapps.vaikaparts.repository.model.exchange.JDemandOutcomeFeedback;
import com.devikapps.vaikaparts.repository.model.user.JResearcher;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class DemandOutcomeFeedbackService {
  private final DemandOutcomeFeedbackRepository feedbackRepository;
  private final ContactUnlockRepository contactUnlockRepository;
  private final UserService userService;
  private final DemandService demandService;
  private final PartMapper partMapper;

  @Transactional(readOnly = true)
  public List<DemandOutcomeFeedbackResponse> listMine() {
    var researcher = currentResearcher();
    return feedbackRepository
        .findPendingForResearcher(researcher.getId())
        .stream()
        .map(this::toResponse)
        .toList();
  }

  @Transactional(readOnly = true)
  public DemandOutcomeFeedbackResponse get(String demandId) {
    var item = ownedFeedback(demandId);
    return toResponse(item);
  }

  @Transactional
  public DemandOutcomeFeedbackResponse answer(String demandId, Boolean found, Boolean helped) {
    var item = ownedFeedback(demandId);
    if ((found == null) == (helped == null)) {
      throw new IllegalArgumentException("Provide exactly one outcome answer");
    }
    if (found != null) {
      if (item.getFound() != null && !item.getFound().equals(found)) {
        throw new IllegalArgumentException("The outcome answer has already been recorded");
      }
      item.setFound(found);
      if (found) demandService.markDemandSatisfiedByResearcher(demandId);
    } else {
      if (!Boolean.TRUE.equals(item.getFound())) {
        throw new IllegalArgumentException(
            "Report whether VaikaParts helped only after finding the part");
      }
      if (!contactUnlockRepository.existsByBuyerIdAndOfferDemandIdAndStatus(
          currentResearcher().getId(), demandId, RELEASED)) {
        throw new IllegalArgumentException("A released seller contact is required");
      }
      item.setHelpedByVaikaparts(helped);
    }
    feedbackRepository.save(item);
    return toResponse(item);
  }

  private JDemandOutcomeFeedback ownedFeedback(String demandId) {
    return feedbackRepository
        .findByDemandIdAndResearcherId(demandId, currentResearcher().getId())
        .orElseThrow(
            () -> new ResourceNotFoundException("No feedback found for demand " + demandId));
  }

  private JResearcher currentResearcher() {
    var user = userService.getCurrentUser();
    if (!(user instanceof JResearcher researcher)) {
      throw new IllegalArgumentException("Researcher account required");
    }
    return researcher;
  }

  private DemandOutcomeFeedbackResponse toResponse(JDemandOutcomeFeedback item) {
    var demand = item.getDemand();
    var part = demand.getPart();
    var title = part == null ? "Votre pièce" : part.getPartName();
    var imageUrls =
        part == null ? List.<java.net.URL>of() : partMapper.toDomain(part).getImageUrls();
    var photo = imageUrls == null || imageUrls.isEmpty() ? null : imageUrls.get(0).toString();
    return new DemandOutcomeFeedbackResponse(
        demand.getId(),
        title,
        photo,
        item.getFound(),
        item.getHelpedByVaikaparts(),
        demand.getStatus());
  }
}
