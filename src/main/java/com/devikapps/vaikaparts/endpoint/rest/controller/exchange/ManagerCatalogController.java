package com.devikapps.vaikaparts.endpoint.rest.controller.exchange;

import com.devikapps.vaikaparts.model.classifier.*;
import com.devikapps.vaikaparts.service.ManagerCatalogService;
import com.devikapps.vaikaparts.service.ManagerCatalogService.Item;
import com.devikapps.vaikaparts.service.ManagerCatalogService.Update;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/v1/manager/catalog")
@RequiredArgsConstructor
public class ManagerCatalogController {
  private final ManagerCatalogService service;

  @GetMapping
  public Page<Item> list(
      @RequestParam(required = false) Integer page,
      @RequestParam(required = false) Integer size,
      @RequestParam(required = false) String q,
      @RequestParam(required = false) PostStatus status,
      @RequestParam(required = false) PartCondition condition,
      @RequestParam(required = false) Boolean reported) {
    return service.list(page, size, q, status, condition, reported);
  }

  @PatchMapping("/{itemId}")
  public Item update(@PathVariable String itemId, @RequestBody Update update) {
    return service.update(itemId, update);
  }
}
