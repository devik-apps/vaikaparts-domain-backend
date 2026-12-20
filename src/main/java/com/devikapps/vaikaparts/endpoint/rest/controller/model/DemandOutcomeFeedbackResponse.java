package com.devikapps.vaikaparts.endpoint.rest.controller.model;

import com.devikapps.vaikaparts.model.classifier.PostStatus;

public record DemandOutcomeFeedbackResponse(
    String demandId,
    String demandTitle,
    String photoUrl,
    Boolean found,
    Boolean helpedByVaikaparts,
    PostStatus status) {}
