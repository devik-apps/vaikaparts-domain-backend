package com.devikapps.vaikaparts.endpoint.rest.controller.model;

import com.devikapps.vaikaparts.repository.model.exchange.CatalogPurchaseReportStatus;
import java.time.OffsetDateTime;

public record CatalogPurchaseReportResponse(
    String id, String itemId, CatalogPurchaseReportStatus status, OffsetDateTime createdAt) {}
