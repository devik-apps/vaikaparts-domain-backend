package com.devikapps.vaikaparts.endpoint.rest.controller.model.clarification;

import java.time.LocalDateTime;

public record ClarificationThreadResponse(
    String id,
    String demandId,
    String offerId,
    String sellerId,
    String sellerName,
    String researcherId,
    String researcherName,
    String partName,
    String partPhotoUrl,
    LocalDateTime createdAt,
    LocalDateTime updatedAt) {}
