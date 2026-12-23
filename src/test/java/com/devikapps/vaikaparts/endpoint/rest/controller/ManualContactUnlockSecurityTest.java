package com.devikapps.vaikaparts.endpoint.rest.controller;

import static com.devikapps.vaikaparts.model.classifier.ContactUnlockStatus.RELEASED;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.devikapps.vaikaparts.config.JwtAuthenticationFilter;
import com.devikapps.vaikaparts.config.sec.SecurityConf;
import com.devikapps.vaikaparts.endpoint.rest.controller.exchange.ManualContactUnlockController;
import com.devikapps.vaikaparts.endpoint.rest.controller.model.ContactUnlockResponse;
import com.devikapps.vaikaparts.repository.UserRepository;
import com.devikapps.vaikaparts.service.AdminContactUnlockService;
import com.devikapps.vaikaparts.service.JwtValidationService;
import com.devikapps.vaikaparts.service.ManualContactUnlockService;
import com.devikapps.vaikaparts.service.UserCreationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(ManualContactUnlockController.class)
@Import({SecurityConf.class, JwtAuthenticationFilter.class})
class ManualContactUnlockSecurityTest {

  @Autowired private MockMvc mvc;
  @MockitoBean private ManualContactUnlockService service;
  @MockitoBean private AdminContactUnlockService adminService;
  @MockitoBean private JwtValidationService jwtValidationService;
  @MockitoBean private UserCreationService userCreationService;
  @MockitoBean private UserRepository userRepository;

  @Test
  void shouldRejectResearcherConfirmation() throws Exception {
    mvc.perform(
            post("/v1/admin/contact-unlocks/unlock-id/confirm")
                .with(user("buyer").roles("RESEARCHER"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
        .andExpect(status().isForbidden());
  }

  @Test
  void shouldRequireAuthenticationForListAndStats() throws Exception {
    mvc.perform(get("/v1/admin/contact-unlocks")).andExpect(status().isUnauthorized());
    mvc.perform(get("/v1/admin/contact-unlocks/stats")).andExpect(status().isUnauthorized());
  }

  @Test
  void shouldRejectNonManagerOnListAndStats() throws Exception {
    mvc.perform(get("/v1/admin/contact-unlocks").with(user("buyer").roles("RESEARCHER")))
        .andExpect(status().isForbidden());
    mvc.perform(get("/v1/admin/contact-unlocks/stats").with(user("buyer").roles("RESEARCHER")))
        .andExpect(status().isForbidden());
  }

  @Test
  void shouldAllowManagerListAndStats() throws Exception {
    when(adminService.list(any(), any(), any(), any(), any(), any(), any(), any()))
        .thenReturn(org.springframework.data.domain.Page.empty());
    when(adminService.stats())
        .thenReturn(
            new com.devikapps.vaikaparts.endpoint.rest.controller.model
                .AdminContactUnlockStatsResponse(0, 0, 0, 0, 0, 0, 0, 0, 0));

    mvc.perform(get("/v1/admin/contact-unlocks").with(user("manager").roles("MANAGER")))
        .andExpect(status().isOk());
    mvc.perform(get("/v1/admin/contact-unlocks/stats").with(user("manager").roles("MANAGER")))
        .andExpect(status().isOk());
  }

  @Test
  void shouldAllowManagerConfirmation() throws Exception {
    when(service.confirm(any(), any(), any()))
        .thenReturn(new ContactUnlockResponse("unlock-id", RELEASED, null));

    mvc.perform(
            post("/v1/admin/contact-unlocks/unlock-id/confirm")
                .with(user("manager").roles("MANAGER"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
        .andExpect(status().isOk());
  }
}
