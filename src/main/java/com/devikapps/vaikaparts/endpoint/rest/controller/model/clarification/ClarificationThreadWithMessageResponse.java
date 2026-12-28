package com.devikapps.vaikaparts.endpoint.rest.controller.model.clarification;

public record ClarificationThreadWithMessageResponse(
    ClarificationThreadResponse thread, ClarificationMessageResponse message) {}
