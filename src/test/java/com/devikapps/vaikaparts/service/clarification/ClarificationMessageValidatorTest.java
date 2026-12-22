package com.devikapps.vaikaparts.service.clarification;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.devikapps.vaikaparts.endpoint.rest.controller.model.clarification.ClarificationMessageRequest;
import com.devikapps.vaikaparts.model.clarification.ClarificationTopic;
import org.junit.jupiter.api.Test;

class ClarificationMessageValidatorTest {

  private final ClarificationMessageValidator validator =
      new ClarificationMessageValidator(new ClarificationContactDetector());

  @Test
  void rejectsContactButPreservesValidText() {
    var request =
        new ClarificationMessageRequest(ClarificationTopic.OTHER, "Contact me@example.com");
    assertThrows(IllegalArgumentException.class, () -> validator.validate(request));
  }

  @Test
  void acceptsAReferenceAndEnforcesBodyBounds() {
    assertDoesNotThrow(
        () ->
            validator.validate(
                new ClarificationMessageRequest(
                    ClarificationTopic.PART_REFERENCE, "Reference ABC-12345678")));
    assertThrows(
        IllegalArgumentException.class,
        () ->
            validator.validate(
                new ClarificationMessageRequest(ClarificationTopic.OTHER, "x".repeat(501))));
  }
}
