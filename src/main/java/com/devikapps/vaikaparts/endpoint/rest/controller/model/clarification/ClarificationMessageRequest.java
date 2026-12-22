package com.devikapps.vaikaparts.endpoint.rest.controller.model.clarification;

import com.devikapps.vaikaparts.model.clarification.ClarificationTopic;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ClarificationMessageRequest(
    @NotNull ClarificationTopic topic, @NotBlank @Size(max = 500) String body) {}
