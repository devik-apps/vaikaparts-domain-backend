package com.devikapps.vaikaparts.endpoint.rest.controller.model;

public record AdminContactUnlockStatsResponse(
    long releasedTotal,
    long releasedManual,
    long releasedPaid,
    long releasedFree,
    long pendingManualReview,
    long pendingPayment,
    long failed,
    long expired,
    long totalRequests) {}
