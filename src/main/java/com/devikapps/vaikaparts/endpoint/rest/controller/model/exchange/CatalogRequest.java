package com.devikapps.vaikaparts.endpoint.rest.controller.model.exchange;

import com.devikapps.vaikaparts.model.classifier.PartCategory;
import com.devikapps.vaikaparts.model.classifier.PartCondition;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.web.multipart.MultipartFile;

public record CatalogRequest(
    @NotBlank @Size(max = 255) String name,
    @NotBlank @Size(max = 255) String carBrand,
    @NotBlank @Size(max = 255) String carModel,
    @NotNull @Min(1900) @Max(2100) Integer carYear,
    @NotNull PartCategory partCategory,
    @NotNull PartCondition condition,
    @NotNull @Positive @Digits(integer = 17, fraction = 2) BigDecimal price,
    @NotBlank @Size(max = 1000) String description,
    List<MultipartFile> images) {}
