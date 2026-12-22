package com.devikapps.vaikaparts.service.clarification;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.devikapps.vaikaparts.endpoint.rest.controller.model.clarification.ClarificationMessageRequest;
import com.devikapps.vaikaparts.model.clarification.ClarificationTopic;
import com.devikapps.vaikaparts.model.classifier.PostStatus;
import com.devikapps.vaikaparts.model.classifier.UserType;
import com.devikapps.vaikaparts.repository.ClarificationMessageRepository;
import com.devikapps.vaikaparts.repository.ClarificationThreadRepository;
import com.devikapps.vaikaparts.repository.DemandRepository;
import com.devikapps.vaikaparts.repository.OfferRepository;
import com.devikapps.vaikaparts.repository.model.clarification.JClarificationThread;
import com.devikapps.vaikaparts.repository.model.exchange.JDemand;
import com.devikapps.vaikaparts.repository.model.user.JResearcher;
import com.devikapps.vaikaparts.repository.model.user.JSeller;
import com.devikapps.vaikaparts.repository.model.user.JUser;
import com.devikapps.vaikaparts.service.UserService;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ClarificationServiceTest {

  @Test
  void rejectsHorizontalThreadAccessBeforeLoadingMessages() {
    var threadRepository = mock(ClarificationThreadRepository.class);
    var userService = mock(UserService.class);
    var outsider = JUser.builder().id("outsider").userType(UserType.RESEARCHER).build();
    var thread =
        JClarificationThread.builder()
            .id("thread-1")
            .seller(JSeller.builder().id("seller-1").build())
            .researcher(JResearcher.builder().id("researcher-1").build())
            .demand(JDemand.builder().id("demand-1").status(PostStatus.PUBLISHED).build())
            .build();
    when(userService.getCurrentUser()).thenReturn(outsider);
    when(threadRepository.findById("thread-1")).thenReturn(Optional.of(thread));

    var service = service(threadRepository, userService);

    assertThrows(
        org.springframework.security.authorization.AuthorizationDeniedException.class,
        () ->
            service.addMessage(
                "thread-1", new ClarificationMessageRequest(ClarificationTopic.OTHER, "Question")));
  }

  @Test
  void rejectsRepliesToClosedDemandWithConflictException() {
    var threadRepository = mock(ClarificationThreadRepository.class);
    var userService = mock(UserService.class);
    var seller = JSeller.builder().id("seller-1").userType(UserType.SELLER).build();
    var thread =
        JClarificationThread.builder()
            .id("thread-1")
            .seller(seller)
            .researcher(JResearcher.builder().id("researcher-1").build())
            .demand(JDemand.builder().id("demand-1").status(PostStatus.CLOSED).build())
            .build();
    when(userService.getCurrentUser()).thenReturn(seller);
    when(threadRepository.findById("thread-1")).thenReturn(Optional.of(thread));

    var service = service(threadRepository, userService);

    assertThrows(
        ClarificationClosedException.class,
        () ->
            service.addMessage(
                "thread-1", new ClarificationMessageRequest(ClarificationTopic.OTHER, "Question")));
  }

  private ClarificationService service(
      ClarificationThreadRepository threadRepository, UserService userService) {
    return new ClarificationService(
        threadRepository,
        mock(ClarificationMessageRepository.class),
        mock(DemandRepository.class),
        mock(OfferRepository.class),
        userService,
        new ClarificationMessageValidator(new ClarificationContactDetector()));
  }
}
