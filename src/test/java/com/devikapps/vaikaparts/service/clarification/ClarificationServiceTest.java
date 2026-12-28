package com.devikapps.vaikaparts.service.clarification;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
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
import com.devikapps.vaikaparts.repository.model.exchange.JOffer;
import com.devikapps.vaikaparts.repository.model.clarification.JClarificationMessage;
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
    var messageRepository = mock(ClarificationMessageRepository.class);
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

    var service = service(threadRepository, messageRepository, userService);

    assertThrows(
        org.springframework.security.authorization.AuthorizationDeniedException.class,
        () ->
            service.addMessage(
                "thread-1", new ClarificationMessageRequest(null, "me@example.com")));
    verifyNoInteractions(messageRepository);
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

  @Test
  void sellerMayReplyWhenOnlyTheOfferIsClosed() {
    var threadRepository = mock(ClarificationThreadRepository.class);
    var messageRepository = mock(ClarificationMessageRepository.class);
    var userService = mock(UserService.class);
    var seller = JSeller.builder().id("seller-1").userType(UserType.SELLER).name("Seller").build();
    var thread =
        JClarificationThread.builder()
            .id("thread-1")
            .seller(seller)
            .researcher(JResearcher.builder().id("researcher-1").build())
            .demand(JDemand.builder().id("demand-1").status(PostStatus.PUBLISHED).build())
            .offer(JOffer.builder().id("offer-1").status(PostStatus.CLOSED).build())
            .build();
    var message =
        JClarificationMessage.builder()
            .id("message-1")
            .thread(thread)
            .sender(seller)
            .topic(ClarificationTopic.OTHER)
            .body("Question")
            .build();
    when(userService.getCurrentUser()).thenReturn(seller);
    when(threadRepository.findById("thread-1")).thenReturn(Optional.of(thread));
    when(messageRepository.saveAndFlush(any())).thenReturn(message);

    assertDoesNotThrow(
        () ->
            service(threadRepository, messageRepository, userService)
                .addMessage(
                    "thread-1", new ClarificationMessageRequest(ClarificationTopic.OTHER, "Question")));
    verify(messageRepository).saveAndFlush(any());
  }

  @Test
  void researcherCannotReplyBeforeAnActiveOfferExists() {
    var threadRepository = mock(ClarificationThreadRepository.class);
    var userService = mock(UserService.class);
    var researcher =
        JResearcher.builder().id("researcher-1").userType(UserType.RESEARCHER).build();
    var thread =
        JClarificationThread.builder()
            .id("thread-1")
            .seller(JSeller.builder().id("seller-1").build())
            .researcher(researcher)
            .demand(JDemand.builder().id("demand-1").status(PostStatus.PUBLISHED).build())
            .build();
    when(userService.getCurrentUser()).thenReturn(researcher);
    when(threadRepository.findById("thread-1")).thenReturn(Optional.of(thread));

    assertThrows(
        ClarificationClosedException.class,
        () ->
            service(threadRepository, userService)
                .addMessage(
                    "thread-1", new ClarificationMessageRequest(ClarificationTopic.OTHER, "Question")));
  }

  @Test
  void missingThreadIs404BeforeContactValidation() {
    var threadRepository = mock(ClarificationThreadRepository.class);
    var userService = mock(UserService.class);
    when(userService.getCurrentUser())
        .thenReturn(JResearcher.builder().id("researcher-1").userType(UserType.RESEARCHER).build());
    when(threadRepository.findById("missing")).thenReturn(Optional.empty());

    assertThrows(
        jakarta.persistence.EntityNotFoundException.class,
        () ->
            service(threadRepository, userService)
                .addMessage(
                    "missing",
                    new ClarificationMessageRequest(ClarificationTopic.OTHER, "me@example.com")));
  }

  @Test
  void draftAndPendingDemandsReturnConflictBeforeBodyValidation() {
    for (var status : new PostStatus[] {PostStatus.DRAFT, PostStatus.PENDING}) {
      var threadRepository = mock(ClarificationThreadRepository.class);
      var userService = mock(UserService.class);
      var seller = JSeller.builder().id("seller-1").userType(UserType.SELLER).build();
      var thread =
          JClarificationThread.builder()
              .id("thread-1")
              .seller(seller)
              .researcher(JResearcher.builder().id("researcher-1").build())
              .demand(JDemand.builder().id("demand-1").status(status).build())
              .build();
      when(userService.getCurrentUser()).thenReturn(seller);
      when(threadRepository.findById("thread-1")).thenReturn(Optional.of(thread));

      assertThrows(
          ClarificationClosedException.class,
          () ->
              service(threadRepository, userService)
                  .addMessage(
                      "thread-1", new ClarificationMessageRequest(null, "me@example.com")));
    }
  }

  @Test
  void draftAndPendingOffersReturnConflictBeforeBodyValidation() {
    for (var status : new PostStatus[] {PostStatus.DRAFT, PostStatus.PENDING}) {
      var threadRepository = mock(ClarificationThreadRepository.class);
      var offerRepository = mock(OfferRepository.class);
      var userService = mock(UserService.class);
      var researcher =
          JResearcher.builder().id("researcher-1").userType(UserType.RESEARCHER).build();
      var demand =
          JDemand.builder()
              .id("demand-1")
              .status(PostStatus.PUBLISHED)
              .researcher(researcher)
              .build();
      var offer =
          JOffer.builder()
              .id("offer-1")
              .status(status)
              .demand(demand)
              .seller(JSeller.builder().id("seller-1").build())
              .build();
      when(userService.getCurrentUser()).thenReturn(researcher);
      when(offerRepository.findByIdWithRelations("offer-1")).thenReturn(Optional.of(offer));

      assertThrows(
          ClarificationClosedException.class,
          () ->
              service(
                      threadRepository,
                      mock(ClarificationMessageRepository.class),
                      mock(DemandRepository.class),
                      offerRepository,
                      userService)
                  .createFromOffer(
                      "offer-1", new ClarificationMessageRequest(null, "me@example.com")));
    }
  }

  @Test
  void recoversFromConcurrentOfferThreadUniqueConflictAndUsesOneThread() {
    var threadRepository = mock(ClarificationThreadRepository.class);
    var messageRepository = mock(ClarificationMessageRepository.class);
    var demandRepository = mock(DemandRepository.class);
    var offerRepository = mock(OfferRepository.class);
    var userService = mock(UserService.class);
    var researcher =
        JResearcher.builder().id("researcher-1").userType(UserType.RESEARCHER).name("Researcher").build();
    var demand =
        JDemand.builder().id("demand-1").status(PostStatus.PUBLISHED).researcher(researcher).build();
    var seller = JSeller.builder().id("seller-1").userType(UserType.SELLER).name("Seller").build();
    var offer =
        JOffer.builder().id("offer-1").status(PostStatus.PUBLISHED).demand(demand).seller(seller).build();
    var existingThread =
        JClarificationThread.builder()
            .id("thread-existing")
            .demand(demand)
            .seller(seller)
            .researcher(researcher)
            .offer(offer)
            .createdAt(java.time.LocalDateTime.now())
            .updatedAt(java.time.LocalDateTime.now())
            .build();
    var message =
        JClarificationMessage.builder()
            .id("message-1")
            .thread(existingThread)
            .sender(researcher)
            .topic(ClarificationTopic.OTHER)
            .body("Question")
            .createdAt(java.time.LocalDateTime.now())
            .build();
    when(userService.getCurrentUser()).thenReturn(researcher);
    when(offerRepository.findByIdWithRelations("offer-1")).thenReturn(Optional.of(offer));
    when(demandRepository.findByIdForUpdate("demand-1")).thenReturn(Optional.of(demand));
    when(threadRepository.findByDemandIdAndSellerId("demand-1", "seller-1"))
        .thenReturn(Optional.empty(), Optional.of(existingThread));
    when(threadRepository.findByIdWithResponseRelations("thread-existing"))
        .thenReturn(Optional.of(existingThread));
    when(threadRepository.saveAndFlush(any()))
        .thenThrow(new org.springframework.dao.DataIntegrityViolationException("duplicate thread"));
    when(messageRepository.saveAndFlush(any())).thenReturn(message);

    var result =
        service(threadRepository, messageRepository, demandRepository, offerRepository, userService)
            .createFromOffer(
                "offer-1", new ClarificationMessageRequest(ClarificationTopic.OTHER, "Question"));

    org.junit.jupiter.api.Assertions.assertEquals("thread-existing", result.thread().id());
    verify(threadRepository).saveAndFlush(any());
    verify(messageRepository).saveAndFlush(any());
  }

  private ClarificationService service(
      ClarificationThreadRepository threadRepository, UserService userService) {
    return service(threadRepository, mock(ClarificationMessageRepository.class), userService);
  }

  private ClarificationService service(
      ClarificationThreadRepository threadRepository,
      ClarificationMessageRepository messageRepository,
      UserService userService) {
    return service(
        threadRepository,
        messageRepository,
        mock(DemandRepository.class),
        mock(OfferRepository.class),
        userService);
  }

  private ClarificationService service(
      ClarificationThreadRepository threadRepository,
      ClarificationMessageRepository messageRepository,
      DemandRepository demandRepository,
      OfferRepository offerRepository,
      UserService userService) {
    return new ClarificationService(
        threadRepository,
        messageRepository,
        demandRepository,
        offerRepository,
        userService,
        new ClarificationMessageValidator(new ClarificationContactDetector()));
  }
}
