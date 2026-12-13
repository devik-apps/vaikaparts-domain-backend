package com.devikapps.vaikaparts.service;

import static com.devikapps.vaikaparts.model.classifier.PostStatus.PUBLISHED;
import static com.devikapps.vaikaparts.model.classifier.PostStatus.SATISFIED;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.devikapps.vaikaparts.endpoint.rest.controller.ApiExceptionHandler;
import com.devikapps.vaikaparts.endpoint.rest.controller.exchange.CatalogFraudReportController;
import com.devikapps.vaikaparts.endpoint.rest.controller.model.CatalogFraudReportResponse;
import com.devikapps.vaikaparts.exception.ResourceNotFoundException;
import com.devikapps.vaikaparts.model.classifier.UserStatus;
import com.devikapps.vaikaparts.repository.CatalogFraudReportRepository;
import com.devikapps.vaikaparts.repository.LockedCatalogItemRepository;
import com.devikapps.vaikaparts.repository.model.exchange.JCatalogFraudReport;
import com.devikapps.vaikaparts.repository.model.exchange.JCatalogItem;
import com.devikapps.vaikaparts.repository.model.user.JResearcher;
import com.devikapps.vaikaparts.repository.model.user.JSeller;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

@ExtendWith(MockitoExtension.class)
class CatalogFraudReportServiceTest {
  @Mock LockedCatalogItemRepository items;
  @Mock CatalogFraudReportRepository reports;
  @Mock UserService users;
  @InjectMocks CatalogFraudReportService service;

  private JCatalogItem publishedItem() {
    var seller = new JSeller();
    seller.setStatus(UserStatus.ENABLED);
    var item = new JCatalogItem();
    item.setSeller(seller);
    item.setStatus(PUBLISHED);
    when(items.findLocked("item")).thenReturn(Optional.of(item));
    return item;
  }

  @Test
  void createsTrimmedReportAndMapsUniqueConstraintViolationToConflict() throws Exception {
    var item = publishedItem();
    var researcher = new JResearcher();
    when(users.getCurrentResearcher()).thenReturn(researcher);
    var mvc =
        MockMvcBuilders.standaloneSetup(new CatalogFraudReportController(service))
            .setControllerAdvice(new ApiExceptionHandler())
            .build();
    var reason = "x".repeat(1000);
    var request =
        post("/v1/catalog/item/fraud-reports")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"reason\":\"  " + reason + "  \"}");
    mvc.perform(request).andExpect(status().isCreated()).andExpect(content().string(""));
    var capture = ArgumentCaptor.forClass(JCatalogFraudReport.class);
    verify(reports).saveAndFlush(capture.capture());
    var report = capture.getValue();
    assertSame(item, report.getItem());
    assertSame(researcher, report.getReporter());
    assertEquals(reason, report.getReason());
    assertNotNull(report.getCreatedAt());
    assertNotNull(report.getId());
    assertEquals(PUBLISHED, item.getStatus());
    when(reports.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("duplicate"));
    mvc.perform(request).andExpect(status().isConflict());
  }

  @Test
  void rejectsMissingBlankAndOversizedReasons() {
    for (var reason : new String[] {null, "", " \t\n", "x".repeat(1001)}) {
      assertThrows(IllegalArgumentException.class, () -> service.report("item", reason));
    }
    verifyNoInteractions(items, reports);
  }

  @Test
  void hidesSoldItemsAndItemsFromDisabledSellers() {
    var item = publishedItem();
    item.setStatus(SATISFIED);
    assertThrows(ResourceNotFoundException.class, () -> service.report("item", "fake"));
    item.setStatus(PUBLISHED);
    item.getSeller().setStatus(UserStatus.DISABLED);
    assertThrows(ResourceNotFoundException.class, () -> service.report("item", "fake"));
    verifyNoInteractions(reports);
  }

  @Test
  void verifiesRolesBeforeLookingUpItem() {
    when(users.getCurrentManager()).thenThrow(SecurityException.class);
    when(users.getCurrentResearcher()).thenThrow(SecurityException.class);
    assertThrows(SecurityException.class, () -> service.list("item"));
    assertThrows(SecurityException.class, () -> service.report("item", "fake"));
    verifyNoInteractions(items, reports);
  }

  @Test
  void managerGetsReportDetailsWithoutReporterIdentity() {
    var report = new JCatalogFraudReport();
    report.setId("id");
    report.setReason("fake");
    report.setCreatedAt(OffsetDateTime.now());
    when(items.existsById("item")).thenReturn(true);
    when(reports.findByItemIdOrderByCreatedAtDesc("item")).thenReturn(List.of(report));

    assertEquals(
        List.of(new CatalogFraudReportResponse("id", "fake", report.getCreatedAt())),
        service.list("item"));
    verify(users).getCurrentManager();
  }
}
