package com.devikapps.vaikaparts.endpoint.rest.controller.exchange;

import com.devikapps.vaikaparts.endpoint.rest.controller.model.CatalogPurchaseReportResponse;
import com.devikapps.vaikaparts.repository.model.exchange.CatalogPurchaseReportStatus;
import com.devikapps.vaikaparts.service.CatalogPurchaseReportService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/v1/catalog/{itemId}/purchase-reports")
@RequiredArgsConstructor
public class CatalogPurchaseReportController {
  private final CatalogPurchaseReportService service;

  @PostMapping
  public CatalogPurchaseReportResponse report(@PathVariable String itemId) {
    return service.report(itemId);
  }

  @GetMapping
  public List<CatalogPurchaseReportResponse> list(@PathVariable String itemId) {
    return service.list(itemId);
  }

  @PatchMapping("/{reportId}")
  public CatalogPurchaseReportResponse decide(
      @PathVariable String itemId,
      @PathVariable String reportId,
      @RequestParam CatalogPurchaseReportStatus decision) {
    return service.decide(itemId, reportId, decision);
  }
}
