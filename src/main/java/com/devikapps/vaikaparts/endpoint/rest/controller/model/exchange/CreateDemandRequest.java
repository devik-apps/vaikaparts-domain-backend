package com.devikapps.vaikaparts.endpoint.rest.controller.model.exchange;

import jakarta.validation.constraints.NotNull;

public record CreateDemandRequest(
    String description,
    @NotNull(message = "Part is required") RestPart part) {}
