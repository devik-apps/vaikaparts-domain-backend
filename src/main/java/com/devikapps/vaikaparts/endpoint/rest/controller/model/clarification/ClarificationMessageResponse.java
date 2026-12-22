package com.devikapps.vaikaparts.endpoint.rest.controller.model.clarification;

import com.devikapps.vaikaparts.model.clarification.ClarificationTopic;
import java.time.LocalDateTime;

public record ClarificationMessageResponse(
    String id,
    String threadId,
    ClarificationTopic topic,
    String body,
    String authorId,
    String authorName,
    LocalDateTime createdAt) {}
