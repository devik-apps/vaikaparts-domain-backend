package com.devikapps.vaikaparts.endpoint.rest.controller;

import static com.devikapps.vaikaparts.model.classifier.ContactUnlockStatus.RELEASED;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.devikapps.vaikaparts.config.JacksonConf;
import com.devikapps.vaikaparts.endpoint.rest.controller.exchange.ManualContactUnlockController;
import com.devikapps.vaikaparts.endpoint.rest.controller.model.AdminContactUnlockResponse;
import com.devikapps.vaikaparts.endpoint.rest.controller.model.AdminContactUnlockStatsResponse;
import com.devikapps.vaikaparts.endpoint.rest.controller.model.ContactUnlockResponse;
import com.devikapps.vaikaparts.model.classifier.ContactUnlockCategory;
import com.devikapps.vaikaparts.service.AdminContactUnlockService;
import com.devikapps.vaikaparts.service.ManualContactUnlockService;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

@ExtendWith(MockitoExtension.class)
class ManualContactUnlockControllerTest {

  @Mock private ManualContactUnlockService service;
  @Mock private AdminContactUnlockService adminService;
  private MockMvc mvc;

  @BeforeEach
  void setUp() {
    mvc =
        MockMvcBuilders.standaloneSetup(new ManualContactUnlockController(service, adminService))
            .setControllerAdvice(new ApiExceptionHandler())
            .setMessageConverters(
                new MappingJackson2HttpMessageConverter(new JacksonConf().objectMapper()))
            .build();
  }

  @Test
  void shouldConfirmManualPayment() throws Exception {
    when(service.confirm("unlock-id", "TX-1", "Validé visuellement"))
        .thenReturn(new ContactUnlockResponse("unlock-id", RELEASED, null));

    mvc.perform(
            post("/v1/admin/contact-unlocks/unlock-id/confirm")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"payment_reference\":\"TX-1\",\"review_note\":\"Validé visuellement\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.unlock_request_id").value("unlock-id"))
        .andExpect(jsonPath("$.status").value("RELEASED"));

    verify(service).confirm("unlock-id", "TX-1", "Validé visuellement");
  }

  @Test
  void shouldReturnPaginatedListWithFilters() throws Exception {
    var row =
        new AdminContactUnlockResponse(
            "unlock-id",
            "MANUAL_ORANGE_MONEY",
            ContactUnlockCategory.MANUAL,
            RELEASED,
            null,
            null,
            null,
            null,
            null,
            new BigDecimal("3000"),
            "TX-1",
            null,
            null,
            OffsetDateTime.now(),
            null,
            null,
            null,
            null,
            "offer-id",
            "Plaquettes",
            150.0,
            "buyer-id",
            "Buyer",
            "0321111111",
            "seller-id",
            "Seller");
    when(adminService.list(
            0, 20, ContactUnlockCategory.MANUAL, RELEASED, null, "Buyer", null, null))
        .thenReturn(new PageImpl<>(List.of(row), PageRequest.of(0, 20), 1));

    mvc.perform(
            get("/v1/admin/contact-unlocks")
                .queryParam("page", "0")
                .queryParam("size", "20")
                .queryParam("category", "MANUAL")
                .queryParam("status", "RELEASED")
                .queryParam("q", "Buyer"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content[0].unlock_request_id").value("unlock-id"))
        .andExpect(jsonPath("$.content[0].category").value("MANUAL"))
        .andExpect(jsonPath("$.total_elements").value(1));
  }

  @Test
  void shouldReturnStats() throws Exception {
    when(adminService.stats())
        .thenReturn(new AdminContactUnlockStatsResponse(5, 2, 2, 1, 3, 1, 0, 0, 9));

    mvc.perform(get("/v1/admin/contact-unlocks/stats"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.released_total").value(5))
        .andExpect(jsonPath("$.released_manual").value(2))
        .andExpect(jsonPath("$.released_paid").value(2))
        .andExpect(jsonPath("$.released_free").value(1))
        .andExpect(jsonPath("$.pending_manual_review").value(3));
  }

  @Test
  void shouldRejectInvalidFilterValue() throws Exception {
    mvc.perform(get("/v1/admin/contact-unlocks").queryParam("category", "UNKNOWN"))
        .andExpect(status().isBadRequest());
  }

  @Test
  void shouldRejectInvalidPagination() throws Exception {
    when(adminService.list(any(), any(), any(), any(), any(), any(), any(), any()))
        .thenThrow(new IllegalArgumentException("Page cannot be negative"));

    mvc.perform(get("/v1/admin/contact-unlocks").queryParam("page", "-1"))
        .andExpect(status().isBadRequest());
  }
}
