package com.devikapps.vaikaparts.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.devikapps.vaikaparts.config.JacksonConf;
import com.devikapps.vaikaparts.exception.ResourceNotFoundException;
import com.devikapps.vaikaparts.mapper.exchange.DemandMapper;
import com.devikapps.vaikaparts.mapper.user.SellerMapper;
import com.devikapps.vaikaparts.model.classifier.PartCategory;
import com.devikapps.vaikaparts.model.classifier.PostStatus;
import com.devikapps.vaikaparts.model.classifier.UserStatus;
import com.devikapps.vaikaparts.model.classifier.UserType;
import com.devikapps.vaikaparts.model.exchange.Demand;
import com.devikapps.vaikaparts.model.exchange.Part;
import com.devikapps.vaikaparts.model.user.Researcher;
import com.devikapps.vaikaparts.model.user.Seller;
import com.devikapps.vaikaparts.repository.DemandRepository;
import com.devikapps.vaikaparts.repository.UserRepository;
import com.devikapps.vaikaparts.repository.model.exchange.JDemand;
import com.devikapps.vaikaparts.repository.model.user.JResearcher;
import com.devikapps.vaikaparts.repository.model.user.JSeller;
import com.devikapps.vaikaparts.service.util.Paginator;
import java.time.LocalDateTime;
import java.time.Year;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

class PublicDiscoveryServiceTest {
  private final UserRepository users = mock(UserRepository.class);
  private final DemandRepository demands = mock(DemandRepository.class);
  private final SellerMapper sellers = mock(SellerMapper.class);
  private final DemandMapper demandMapper = mock(DemandMapper.class);
  private final PublicDiscoveryService service =
      new PublicDiscoveryService(users, demands, sellers, demandMapper, new Paginator());

  @Test
  void sellerListUsesEnabledSellersAndPublicFieldsOnly() throws Exception {
    var entity = JSeller.builder().id("seller").status(UserStatus.ENABLED).build();
    var seller =
        Seller.builder()
            .id("seller")
            .garageName("Garage")
            .email("private@example.com")
            .phoneNumber("private")
            .build();
    when(users.findAllByUserTypeAndStatus(
            eq(UserType.SELLER), eq(UserStatus.ENABLED), any(Pageable.class)))
        .thenReturn(new PageImpl<>(List.of(entity)));
    when(sellers.toSeller(entity)).thenReturn(seller);
    var result = service.sellers(0, 10);
    assertEquals("Garage", result.getContent().getFirst().garageName());
    assertEquals(1, result.getTotalElements());
    var json = new JacksonConf().objectMapper().writeValueAsString(result.getContent().getFirst());
    assertFalse(json.contains("private@example.com"));
    assertFalse(json.contains("phone_number"));
    assertFalse(json.contains("supabase_user_id"));
  }

  @Test
  void sellerDetailRejectsMissingOrDisabledSellers() {
    when(users.findJUserById("missing")).thenReturn(Optional.empty());
    when(users.findJUserById("disabled"))
        .thenReturn(
            Optional.of(JSeller.builder().id("disabled").status(UserStatus.SUSPENDED).build()));
    when(users.findJUserById("buyer"))
        .thenReturn(
            Optional.of(JResearcher.builder().id("buyer").status(UserStatus.ENABLED).build()));
    assertThrows(ResourceNotFoundException.class, () -> service.seller("missing"));
    assertThrows(ResourceNotFoundException.class, () -> service.seller("disabled"));
    assertThrows(ResourceNotFoundException.class, () -> service.seller("buyer"));
  }

  @Test
  void publicDemandContainsPartButNotResearcher() throws Exception {
    var entity = JDemand.builder().id("d1").status(PostStatus.PUBLISHED).build();
    var demand =
        Demand.builder()
            .id("d1")
            .description("Phare")
            .createdAt(LocalDateTime.of(2026, 1, 1, 12, 0))
            .part(
                Part.builder()
                    .id("p1")
                    .name("Phare")
                    .carYear(Year.of(2020))
                    .partCategory(PartCategory.HEADLIGHTS)
                    .build())
            .researcher(Researcher.builder().phoneNumber("private").build())
            .build();
    when(demands.findAllPublishedWithRelations(any(Pageable.class)))
        .thenReturn(new PageImpl<>(List.of(entity)));
    when(demandMapper.toDomain(entity)).thenReturn(demand);
    var response = service.demands(0, 10).getContent().getFirst();
    assertEquals("d1", response.id());
    assertEquals("Phare", response.part().name());
    assertEquals(2020, response.part().carYear());
    var mapper = new JacksonConf().objectMapper();
    var json = mapper.writeValueAsString(response);
    assertFalse(json.contains("researcher"));
    assertFalse(json.contains("private"));
    assertFalse(json.contains("image_keys"));
    assertTrue(mapper.readTree(json).path("part").path("car_year").isIntegralNumber(), json);
    verify(demands)
        .findAllPublishedWithRelations(
            argThat(page -> page.getSort().getOrderFor("createdAt").isDescending()));
  }
}
