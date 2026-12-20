package com.devikapps.vaikaparts.endpoint.rest.controller.exchange;

import com.devikapps.vaikaparts.endpoint.rest.controller.model.DemandOutcomeFeedbackResponse;
import com.devikapps.vaikaparts.service.DemandOutcomeFeedbackService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class DemandOutcomeFeedbackController {
  private final DemandOutcomeFeedbackService service;

  @GetMapping("/v1/researchers/me/demand-outcome-feedback")
  public List<DemandOutcomeFeedbackResponse> listMine() { return service.listMine(); }

  @GetMapping("/v1/demands/{demandId}/outcome-feedback")
  public DemandOutcomeFeedbackResponse get(@PathVariable String demandId) { return service.get(demandId); }

  @PatchMapping("/v1/demands/{demandId}/outcome-feedback")
  public DemandOutcomeFeedbackResponse answer(@PathVariable String demandId, @RequestBody Answer body) {
    return service.answer(demandId, body.found(), body.helpedByVaikaparts());
  }

  public record Answer(Boolean found, Boolean helpedByVaikaparts) {}
}
