package com.devikapps.vaikaparts.endpoint.rest.controller.exchange;

import com.devikapps.vaikaparts.endpoint.rest.controller.model.PublicDemandResponse;
import com.devikapps.vaikaparts.service.PublicDiscoveryService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/public/demands")
@RequiredArgsConstructor
public class PublicDemandController {
  private final PublicDiscoveryService service;

  @GetMapping
  public Page<PublicDemandResponse> demands(
      @RequestParam(required = false) Integer page, @RequestParam(required = false) Integer size) {
    return service.demands(page, size);
  }
}
