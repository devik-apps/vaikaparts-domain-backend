package com.devikapps.vaikaparts.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.devikapps.vaikaparts.model.classifier.*;
import com.devikapps.vaikaparts.repository.*;
import com.devikapps.vaikaparts.repository.model.exchange.JCatalogItem;
import com.devikapps.vaikaparts.repository.model.user.JSeller;
import com.devikapps.vaikaparts.service.ManagerCatalogService.Update;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import jakarta.validation.Validation;
import java.math.BigDecimal;
import java.util.*;
import org.junit.jupiter.api.Test;

class ManagerCatalogServiceTest {
  private final UserService users = mock(UserService.class);
  private final CatalogRepository items = mock(CatalogRepository.class);
  private final CatalogFraudReportRepository reports = mock(CatalogFraudReportRepository.class);
  private final ManagerCatalogService service =
      new ManagerCatalogService(
          users,
          new CatalogService(items, users, null, null, null),
          items,
          reports,
          Validation.buildDefaultValidatorFactory().getValidator());
  private final Update suspend =
      new Update(null, null, null, null, null, null, null, null, PostStatus.SUSPENDED);

  @Test
  void nonManagersCannotReadOrWrite() {
    when(users.getCurrentManager()).thenThrow(new IllegalStateException());
    assertThrows(
        IllegalStateException.class, () -> service.list(null, null, null, null, null, true));
    assertThrows(IllegalStateException.class, () -> service.update("id", suspend));
    verifyNoInteractions(items, reports);
  }

  @Test
  void managerSuspensionPreservesDetailsAndReturnsFlatPreview() throws Exception {
    var item = new JCatalogItem();
    item.setId("id");
    item.setSeller(JSeller.builder().id("seller").build());
    item.setName("Phare");
    when(items.findById("id")).thenReturn(Optional.of(item));
    when(reports.countByItemIds(List.of("id"))).thenReturn(Map.of("id", 2L));
    var response = service.update("id", suspend);
    assertTrue(item.isManagerSuspended());
    var mapper =
        new ObjectMapper()
            .findAndRegisterModules()
            .setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE);
    var json = mapper.readTree(mapper.writeValueAsBytes(response));
    assertEquals("Phare", json.path("name").asText());
    assertEquals("SUSPENDED", json.path("status").asText());
    assertEquals(2, json.path("fraud_report_count").asInt());
    var edit =
        new Update(
            " Moteur ",
            "Toyota",
            "Hilux",
            2019,
            PartCategory.ENGINE_PART,
            PartCondition.USED,
            BigDecimal.TEN,
            "Bon état",
            null);
    service.update("id", edit);
    assertEquals("Moteur", item.getName());
    assertTrue(item.isManagerSuspended());
    assertEquals("seller", item.getSeller().getId());
  }
}
