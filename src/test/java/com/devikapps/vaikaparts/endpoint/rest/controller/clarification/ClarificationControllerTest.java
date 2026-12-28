package com.devikapps.vaikaparts.endpoint.rest.controller.clarification;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.devikapps.vaikaparts.endpoint.rest.controller.ApiExceptionHandler;
import com.devikapps.vaikaparts.endpoint.rest.controller.model.clarification.ClarificationMessageRequest;
import com.devikapps.vaikaparts.model.clarification.ClarificationTopic;
import com.devikapps.vaikaparts.service.clarification.ClarificationService;
import com.devikapps.vaikaparts.service.clarification.ClarificationClosedException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class ClarificationControllerTest {

  private final ClarificationService clarificationService = mock(ClarificationService.class);
  private final ObjectMapper objectMapper = new ObjectMapper();
  private MockMvc mockMvc;

  @BeforeEach
  void setUp() {
    mockMvc =
        MockMvcBuilders.standaloneSetup(new ClarificationController(clarificationService))
            .setControllerAdvice(new ApiExceptionHandler())
            .build();
  }

  @Test
  void forwardsOnlyTopicAndBodyAndReturnsCreated() throws Exception {
    var request = new ClarificationMessageRequest(ClarificationTopic.OTHER, "Question");
    when(clarificationService.createFromDemand(any(), any())).thenReturn(null);

    mockMvc
        .perform(
            post("/v1/demands/demand-1/clarifications")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsBytes(request)))
        .andExpect(status().isCreated());

    verify(clarificationService).createFromDemand("demand-1", request);
  }

  @Test
  void rejectsContactPayloadAsBadRequest() throws Exception {
    var request = new ClarificationMessageRequest(ClarificationTopic.OTHER, "me @ example . com");
    when(clarificationService.createFromDemand(any(), any()))
        .thenThrow(new IllegalArgumentException("Message must not contain contact information"));

    mockMvc
        .perform(
            post("/v1/demands/demand-1/clarifications")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsBytes(request)))
        .andExpect(status().isBadRequest());
  }

  @Test
  void letsServiceReturnForbiddenBeforeValidatingInvalidBody() throws Exception {
    when(clarificationService.createFromDemand("demand-1", new ClarificationMessageRequest(null, null)))
        .thenThrow(new org.springframework.security.authorization.AuthorizationDeniedException("denied"));

    mockMvc
        .perform(
            post("/v1/demands/demand-1/clarifications")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
        .andExpect(status().isForbidden());

    verify(clarificationService).createFromDemand("demand-1", new ClarificationMessageRequest(null, null));
  }

  @Test
  void letsServiceReturnNotFoundBeforeValidatingInvalidBody() throws Exception {
    when(clarificationService.createFromDemand("missing", new ClarificationMessageRequest(null, null)))
        .thenThrow(new EntityNotFoundException("Demand missing not found"));

    mockMvc
        .perform(
            post("/v1/demands/missing/clarifications")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
        .andExpect(status().isNotFound());

    verify(clarificationService).createFromDemand("missing", new ClarificationMessageRequest(null, null));
  }

  @Test
  void letsServiceReturnConflictBeforeValidatingInvalidBody() throws Exception {
    when(clarificationService.createFromDemand("closed", new ClarificationMessageRequest(null, null)))
        .thenThrow(new ClarificationClosedException("Demand is not open"));

    mockMvc
        .perform(
            post("/v1/demands/closed/clarifications")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
        .andExpect(status().isConflict());

    verify(clarificationService).createFromDemand("closed", new ClarificationMessageRequest(null, null));
  }
}
