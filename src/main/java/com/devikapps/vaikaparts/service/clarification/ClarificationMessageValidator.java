package com.devikapps.vaikaparts.service.clarification;

import com.devikapps.vaikaparts.endpoint.rest.controller.model.clarification.ClarificationMessageRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ClarificationMessageValidator {

  private final ClarificationContactDetector contactDetector;

  public void validate(ClarificationMessageRequest request) {
    if (request == null) throw new IllegalArgumentException("Message request is required");
    if (request.topic() == null) throw new IllegalArgumentException("Message topic is required");
    if (request.body() == null || request.body().isBlank()) {
      throw new IllegalArgumentException("Message body cannot be blank");
    }
    if (request.body().length() > 500) {
      throw new IllegalArgumentException("Message body cannot exceed 500 characters");
    }
    if (contactDetector.containsContact(request.body())) {
      throw new IllegalArgumentException("Message must not contain contact information");
    }
  }
}
