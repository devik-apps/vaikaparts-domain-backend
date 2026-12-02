package com.devikapps.vaikaparts.endpoint.rest.controller.exchange;

import com.devikapps.vaikaparts.endpoint.rest.controller.model.SellerContactResponse;
import com.devikapps.vaikaparts.service.CatalogFreeContactService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/v1/catalog/{itemId}/contact-unlocks")
@RequiredArgsConstructor
public class CatalogFreeContactController {
  private final CatalogFreeContactService service;

  @PostMapping("/free")
  public ResponseEntity<Void> unlock(@PathVariable String itemId) {
    service.unlock(itemId);
    return ResponseEntity.noContent().build();
  }

  @GetMapping("/me")
  public SellerContactResponse contact(@PathVariable String itemId) {
    return service.contact(itemId);
  }
}
