package com.devikapps.vaikaparts.endpoint.rest.controller.model.clarification;

import java.util.List;

public record ClarificationThreadPageResponse(
    List<ClarificationThreadResponse> content,
    long totalElements,
    int totalPages,
    int number,
    int size) {}
