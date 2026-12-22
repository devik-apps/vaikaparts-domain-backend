package com.devikapps.vaikaparts.model.clarification;

import java.time.LocalDateTime;

public record ClarificationThread(
    String id,
    String demandId,
    String sellerId,
    String researcherId,
    String offerId,
    LocalDateTime createdAt,
    LocalDateTime updatedAt) {}
