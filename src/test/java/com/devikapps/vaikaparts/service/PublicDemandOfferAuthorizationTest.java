package com.devikapps.vaikaparts.service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.devikapps.vaikaparts.event.model.EventProducer;
import com.devikapps.vaikaparts.file.BucketComponent;
import com.devikapps.vaikaparts.mapper.ValueObjectMapper;
import com.devikapps.vaikaparts.mapper.exchange.DemandMapper;
import com.devikapps.vaikaparts.mapper.exchange.OfferMapper;
import com.devikapps.vaikaparts.mapper.user.ManagerMapper;
import com.devikapps.vaikaparts.mapper.user.ResearcherMapper;
import com.devikapps.vaikaparts.mapper.user.SellerMapper;
import com.devikapps.vaikaparts.model.classifier.UserType;
import com.devikapps.vaikaparts.repository.DemandRepository;
import com.devikapps.vaikaparts.repository.OfferRepository;
import com.devikapps.vaikaparts.repository.UserRepository;
import com.devikapps.vaikaparts.repository.model.user.JResearcher;
import com.devikapps.vaikaparts.service.util.ImageUploader;
import com.devikapps.vaikaparts.service.util.Paginator;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

class PublicDemandOfferAuthorizationTest {
  @AfterEach
  void clearSecurityContext() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void authenticatedBuyerCannotSubmitOffer() {
    var userRepository = mock(UserRepository.class);
    var buyer = JResearcher.builder().id("buyer").userType(UserType.RESEARCHER).build();
    when(userRepository.findBySupabaseUserId("buyer-auth")).thenReturn(Optional.of(buyer));
    SecurityContextHolder.getContext()
        .setAuthentication(
            new UsernamePasswordAuthenticationToken(
                "buyer-auth", null, List.of(new SimpleGrantedAuthority("ROLE_USER"))));
    var userService =
        new UserService(
            userRepository,
            mock(ProfilePhotoService.class),
            mock(SellerMapper.class),
            mock(ResearcherMapper.class),
            mock(ManagerMapper.class),
            new Paginator(),
            mock(ValueObjectMapper.class));
    var demandRepository = mock(DemandRepository.class);
    var offerRepository = mock(OfferRepository.class);
    var service =
        new OfferService(
            offerRepository,
            mock(EventProducer.class),
            demandRepository,
            mock(OfferMapper.class),
            mock(DemandMapper.class),
            new SellerService(userService, mock(SellerMapper.class)),
            userService,
            new Paginator(),
            mock(BucketComponent.class),
            mock(ImageUploader.class));

    assertThrows(IllegalStateException.class, () -> service.createOffer("demand", "offer", null));
    verifyNoInteractions(demandRepository, offerRepository);
  }
}
