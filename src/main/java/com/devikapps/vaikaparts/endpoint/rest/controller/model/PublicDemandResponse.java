package com.devikapps.vaikaparts.endpoint.rest.controller.model;

import com.devikapps.vaikaparts.model.classifier.PartCategory;
import java.net.URL;
import java.time.LocalDateTime;
import java.util.List;

public record PublicDemandResponse(
    String id,
    String description,
    LocalDateTime createdAt,
    PublicPart part,
    List<URL> attachedPhotosUrls) {
  public record PublicPart(
      String name,
      String carBrand,
      String carModel,
      Integer carYear,
      PartCategory partCategory,
      List<URL> imageUrls) {}
}
