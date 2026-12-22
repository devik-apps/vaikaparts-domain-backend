package com.devikapps.vaikaparts.endpoint.rest.controller.model.clarification;

import java.util.List;

public record ClarificationMessagePageResponse(
    List<ClarificationMessageResponse> content,
    long totalElements,
    int totalPages,
    int number,
    int size) {}
