package com.devikapps.vaikaparts.endpoint.rest.controller.exchange;

import com.devikapps.vaikaparts.endpoint.rest.controller.model.exchange.CatalogRequest;
import com.devikapps.vaikaparts.endpoint.rest.controller.model.exchange.CatalogResponse;
import com.devikapps.vaikaparts.model.classifier.PartCategory;
import com.devikapps.vaikaparts.model.classifier.PartCondition;
import com.devikapps.vaikaparts.model.classifier.PostStatus;
import com.devikapps.vaikaparts.service.CatalogService;
import jakarta.validation.Valid;
import java.math.BigDecimal;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/v1/catalog")
@RequiredArgsConstructor
public class CatalogController {
  private final CatalogService service;

  @GetMapping
  public Page<CatalogResponse> list(
      @RequestParam(required = false) Integer page,
      @RequestParam(required = false) Integer size,
      @RequestParam(required = false) PartCategory category,
      @RequestParam(required = false) String brand,
      @RequestParam(required = false) String model,
      @RequestParam(required = false) PartCondition condition,
      @RequestParam(required = false) BigDecimal minPrice,
      @RequestParam(required = false) BigDecimal maxPrice,
      @RequestParam(required = false) String search) {
    return service.publicList(
        page, size, category, brand, model, condition, minPrice, maxPrice, search);
  }

  @GetMapping("/mine")
  public Page<CatalogResponse> mine(
      @RequestParam(required = false) Integer page, @RequestParam(required = false) Integer size) {
    return service.mine(page, size);
  }

  @GetMapping("/{id}")
  public CatalogResponse detail(@PathVariable String id) {
    return service.publicDetail(id);
  }

  @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @ResponseStatus(HttpStatus.CREATED)
  public CatalogResponse create(
      @Valid @ModelAttribute CatalogRequest request,
      @RequestParam(defaultValue = "true") boolean published) {
    return service.create(request, published);
  }

  @PatchMapping(value = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public CatalogResponse update(
      @PathVariable String id, @Valid @ModelAttribute CatalogRequest request) {
    return service.update(id, request);
  }

  @PatchMapping("/{id}/status")
  public CatalogResponse status(@PathVariable String id, @RequestParam PostStatus status) {
    return service.status(id, status);
  }
}
