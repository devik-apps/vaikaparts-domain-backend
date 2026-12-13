package com.devikapps.vaikaparts.endpoint.rest.controller.exchange;

import com.devikapps.vaikaparts.endpoint.rest.controller.model.CatalogFraudReportResponse;
import com.devikapps.vaikaparts.service.CatalogFraudReportService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class CatalogFraudReportController {
  private final CatalogFraudReportService service;

  public record FraudReportRequest(String reason) {}

  @PostMapping("/v1/catalog/{itemId}/fraud-reports")
  @ResponseStatus(HttpStatus.CREATED)
  public void report(@PathVariable String itemId, @RequestBody FraudReportRequest request) {
    service.report(itemId, request.reason());
  }

  @GetMapping("/v1/manager/catalog/{itemId}/fraud-reports")
  public List<CatalogFraudReportResponse> list(@PathVariable String itemId) {
    return service.list(itemId);
  }
}
