package com.devikapps.vaikaparts.endpoint.rest.controller.model.exchange;

import com.devikapps.vaikaparts.model.classifier.PartCategory;
import com.devikapps.vaikaparts.model.classifier.PartCondition;
import com.devikapps.vaikaparts.model.classifier.PostStatus;
import java.math.BigDecimal;
import java.net.URL;
import java.time.OffsetDateTime;
import java.util.List;

public record CatalogResponse(
    String id,
    String name,
    String carBrand,
    String carModel,
    int carYear,
    PartCategory partCategory,
    PartCondition condition,
    BigDecimal price,
    String description,
    List<URL> imageUrls,
    PostStatus status,
    String sellerId,
    String sellerName,
    boolean sellerVerified,
    OffsetDateTime createdAt,
    OffsetDateTime updatedAt) {}
