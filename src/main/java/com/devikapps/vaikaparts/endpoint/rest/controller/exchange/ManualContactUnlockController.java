package com.devikapps.vaikaparts.endpoint.rest.controller.exchange;

import com.devikapps.vaikaparts.endpoint.rest.controller.model.AdminContactUnlockResponse;
import com.devikapps.vaikaparts.endpoint.rest.controller.model.AdminContactUnlockStatsResponse;
import com.devikapps.vaikaparts.endpoint.rest.controller.model.ContactUnlockResponse;
import com.devikapps.vaikaparts.endpoint.rest.controller.model.ManualContactUnlockReviewRequest;
import com.devikapps.vaikaparts.model.classifier.ContactUnlockCategory;
import com.devikapps.vaikaparts.model.classifier.ContactUnlockStatus;
import com.devikapps.vaikaparts.service.AdminContactUnlockService;
import com.devikapps.vaikaparts.service.ManualContactUnlockService;
import jakarta.validation.Valid;
import java.time.OffsetDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/admin/contact-unlocks")
@RequiredArgsConstructor
public class ManualContactUnlockController {

  private final ManualContactUnlockService service;
  private final AdminContactUnlockService adminService;

  @GetMapping
  public Page<AdminContactUnlockResponse> list(
      @RequestParam(required = false) Integer page,
      @RequestParam(required = false) Integer size,
      @RequestParam(required = false) ContactUnlockCategory category,
      @RequestParam(required = false) ContactUnlockStatus status,
      @RequestParam(required = false) String provider,
      @RequestParam(required = false) String q,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
          OffsetDateTime from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
          OffsetDateTime to) {
    return adminService.list(page, size, category, status, provider, q, from, to);
  }

  @GetMapping("/stats")
  public AdminContactUnlockStatsResponse stats() {
    return adminService.stats();
  }

  @PostMapping("/{unlockRequestId}/confirm")
  public ContactUnlockResponse confirm(
      @PathVariable String unlockRequestId,
      @Valid @RequestBody ManualContactUnlockReviewRequest request) {
    return service.confirm(unlockRequestId, request.paymentReference(), request.reviewNote());
  }

  @PostMapping("/{unlockRequestId}/reject")
  public ContactUnlockResponse reject(
      @PathVariable String unlockRequestId,
      @Valid @RequestBody ManualContactUnlockReviewRequest request) {
    return service.reject(unlockRequestId, request.reviewNote());
  }
}
