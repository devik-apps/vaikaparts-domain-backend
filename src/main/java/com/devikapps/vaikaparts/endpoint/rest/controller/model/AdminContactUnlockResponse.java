package com.devikapps.vaikaparts.endpoint.rest.controller.model;

import com.devikapps.vaikaparts.model.classifier.ContactUnlockCategory;
import com.devikapps.vaikaparts.model.classifier.ContactUnlockStatus;
import java.math.BigDecimal;
import java.time.OffsetDateTime;

public record AdminContactUnlockResponse(
    String unlockRequestId,
    String provider,
    ContactUnlockCategory category,
    ContactUnlockStatus status,
    String paymentMethod,
    String paymentPhoneNumber,
    BigDecimal paymentAmount,
    BigDecimal paymentFee,
    BigDecimal totalAmount,
    BigDecimal amountDue,
    String paymentReference,
    String paymentId,
    String reviewNote,
    OffsetDateTime createdAt,
    OffsetDateTime paidAt,
    OffsetDateTime releasedAt,
    OffsetDateTime reviewedAt,
    String reviewedBy,
    String offerId,
    String offerTitle,
    Double offerPrice,
    String buyerId,
    String buyerName,
    String buyerPhoneNumber,
    String sellerId,
    String sellerName) {}
