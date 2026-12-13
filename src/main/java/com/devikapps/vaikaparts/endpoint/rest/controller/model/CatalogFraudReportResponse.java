package com.devikapps.vaikaparts.endpoint.rest.controller.model;

import java.time.OffsetDateTime;

public record CatalogFraudReportResponse(String id, String reason, OffsetDateTime createdAt) {}
