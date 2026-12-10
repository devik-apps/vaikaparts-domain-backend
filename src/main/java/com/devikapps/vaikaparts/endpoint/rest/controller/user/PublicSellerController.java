package com.devikapps.vaikaparts.endpoint.rest.controller.user;

import com.devikapps.vaikaparts.endpoint.rest.controller.model.PublicSellerResponse;
import com.devikapps.vaikaparts.service.PublicDiscoveryService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/sellers")
@RequiredArgsConstructor
public class PublicSellerController {
  private final PublicDiscoveryService service;

  @GetMapping
  public Page<PublicSellerResponse> sellers(
      @RequestParam(required = false) Integer page, @RequestParam(required = false) Integer size) {
    return service.sellers(page, size);
  }

  @GetMapping("/{sellerId}")
  public PublicSellerResponse seller(@PathVariable String sellerId) {
    return service.seller(sellerId);
  }
}
