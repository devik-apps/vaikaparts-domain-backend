package com.devikapps.vaikaparts.endpoint.rest.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.devikapps.vaikaparts.config.JwtAuthenticationFilter;
import com.devikapps.vaikaparts.config.sec.SecurityConf;
import com.devikapps.vaikaparts.endpoint.rest.controller.exchange.OfferController;
import com.devikapps.vaikaparts.endpoint.rest.controller.exchange.PublicDemandController;
import com.devikapps.vaikaparts.endpoint.rest.controller.model.PublicSellerResponse;
import com.devikapps.vaikaparts.endpoint.rest.controller.user.PublicSellerController;
import com.devikapps.vaikaparts.endpoint.rest.controller.user.SellerController;
import com.devikapps.vaikaparts.repository.UserRepository;
import com.devikapps.vaikaparts.service.JwtValidationService;
import com.devikapps.vaikaparts.service.OfferService;
import com.devikapps.vaikaparts.service.PublicDiscoveryService;
import com.devikapps.vaikaparts.service.SellerService;
import com.devikapps.vaikaparts.service.UserCreationService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest({
  PublicSellerController.class,
  SellerController.class,
  PublicDemandController.class,
  OfferController.class
})
@Import({SecurityConf.class, JwtAuthenticationFilter.class})
class PublicDiscoverySecurityTest {
  @Autowired private MockMvc mvc;
  @MockitoBean private PublicDiscoveryService discovery;
  @MockitoBean private SellerService sellers;
  @MockitoBean private OfferService offers;
  @MockitoBean private JwtValidationService jwtValidation;
  @MockitoBean private UserCreationService userCreation;
  @MockitoBean private UserRepository users;

  @Test
  void publicListsAreAccessibleWithoutAuthentication() throws Exception {
    when(discovery.sellers(any(), any())).thenReturn(Page.empty());
    when(discovery.demands(any(), any())).thenReturn(Page.empty());
    mvc.perform(get("/sellers")).andExpect(status().isOk());
    mvc.perform(get("/v1/public/demands")).andExpect(status().isOk());
    when(discovery.seller("seller"))
        .thenReturn(
            new PublicSellerResponse(
                "seller", "Garage", null, null, null, null, List.of(), true, false, true));
    mvc.perform(get("/sellers/seller"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.garageName").value("Garage"))
        .andExpect(jsonPath("$.phoneNumber").doesNotExist())
        .andExpect(jsonPath("$.email").doesNotExist())
        .andExpect(jsonPath("$.supabaseUserId").doesNotExist());
  }

  @Test
  void protectedSellerRoutesAndOfferCreationStayProtected() throws Exception {
    mvc.perform(get("/sellers/me")).andExpect(status().isUnauthorized());
    mvc.perform(get("/sellers/all")).andExpect(status().isUnauthorized());
    mvc.perform(get("/sellers/all").with(user("buyer").roles("RESEARCHER")))
        .andExpect(status().isForbidden());
    when(sellers.getSellers(any(), any())).thenReturn(Page.empty());
    mvc.perform(get("/sellers/all").with(user("manager").roles("MANAGER")))
        .andExpect(status().isOk());
    mvc.perform(get("/v1/demands")).andExpect(status().isUnauthorized());
    mvc.perform(post("/v1/offers")).andExpect(status().isUnauthorized());
  }
}
