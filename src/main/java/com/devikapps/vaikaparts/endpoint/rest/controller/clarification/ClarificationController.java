package com.devikapps.vaikaparts.endpoint.rest.controller.clarification;

import com.devikapps.vaikaparts.endpoint.rest.controller.model.clarification.ClarificationMessagePageResponse;
import com.devikapps.vaikaparts.endpoint.rest.controller.model.clarification.ClarificationMessageRequest;
import com.devikapps.vaikaparts.endpoint.rest.controller.model.clarification.ClarificationMessageResponse;
import com.devikapps.vaikaparts.endpoint.rest.controller.model.clarification.ClarificationThreadPageResponse;
import com.devikapps.vaikaparts.endpoint.rest.controller.model.clarification.ClarificationThreadWithMessageResponse;
import com.devikapps.vaikaparts.service.clarification.ClarificationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1")
@RequiredArgsConstructor
public class ClarificationController {

  private final ClarificationService clarificationService;

  @GetMapping("/clarifications")
  public ClarificationThreadPageResponse listThreads(
      @RequestParam(required = false) Integer page, @RequestParam(required = false) Integer size) {
    return clarificationService.listThreads(page, size);
  }

  @GetMapping("/clarifications/{threadId}/messages")
  public ClarificationMessagePageResponse listMessages(
      @PathVariable String threadId,
      @RequestParam(required = false) Integer page,
      @RequestParam(required = false) Integer size) {
    return clarificationService.listMessages(threadId, page, size);
  }

  @PostMapping("/clarifications/{threadId}/messages")
  @ResponseStatus(HttpStatus.CREATED)
  public ClarificationMessageResponse addMessage(
      @PathVariable String threadId, @Valid @RequestBody ClarificationMessageRequest request) {
    return clarificationService.addMessage(threadId, request);
  }

  @PostMapping("/demands/{demandId}/clarifications")
  @ResponseStatus(HttpStatus.CREATED)
  public ClarificationThreadWithMessageResponse createFromDemand(
      @PathVariable String demandId, @Valid @RequestBody ClarificationMessageRequest request) {
    return clarificationService.createFromDemand(demandId, request);
  }

  @PostMapping("/offers/{offerId}/clarifications")
  @ResponseStatus(HttpStatus.CREATED)
  public ClarificationThreadWithMessageResponse createFromOffer(
      @PathVariable String offerId, @Valid @RequestBody ClarificationMessageRequest request) {
    return clarificationService.createFromOffer(offerId, request);
  }
}
