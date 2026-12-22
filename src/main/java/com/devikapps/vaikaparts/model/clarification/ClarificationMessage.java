package com.devikapps.vaikaparts.model.clarification;

import java.time.LocalDateTime;

public record ClarificationMessage(
    String id,
    String threadId,
    String senderId,
    ClarificationTopic topic,
    String body,
    LocalDateTime createdAt) {}
