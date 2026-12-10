package com.devikapps.vaikaparts.endpoint.rest.controller.model;

import com.devikapps.vaikaparts.model.classifier.Arrondissement;
import com.devikapps.vaikaparts.model.classifier.City;
import com.devikapps.vaikaparts.model.classifier.PartCategory;
import com.devikapps.vaikaparts.model.classifier.Region;
import java.net.URL;
import java.util.List;

public record PublicSellerResponse(
    String id,
    String garageName,
    URL profileImgUrl,
    City city,
    Region region,
    Arrondissement arrondissement,
    List<PartCategory> categoryList,
    Boolean handleAllCategory,
    Boolean isDeliverying,
    Boolean isVerified) {}
