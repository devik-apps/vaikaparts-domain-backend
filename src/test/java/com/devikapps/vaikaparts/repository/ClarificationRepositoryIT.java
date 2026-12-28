package com.devikapps.vaikaparts.repository;

import static com.devikapps.vaikaparts.model.classifier.PostStatus.PUBLISHED;
import static com.devikapps.vaikaparts.model.classifier.UserStatus.ENABLED;
import static com.devikapps.vaikaparts.model.classifier.UserType.RESEARCHER;
import static com.devikapps.vaikaparts.model.classifier.UserType.SELLER;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.devikapps.vaikaparts.conf.FacadeIT;
import com.devikapps.vaikaparts.model.clarification.ClarificationTopic;
import com.devikapps.vaikaparts.service.clarification.ClarificationThreadCreationService;
import com.devikapps.vaikaparts.repository.model.clarification.JClarificationMessage;
import com.devikapps.vaikaparts.repository.model.clarification.JClarificationThread;
import com.devikapps.vaikaparts.repository.model.exchange.JDemand;
import com.devikapps.vaikaparts.repository.model.exchange.JOffer;
import com.devikapps.vaikaparts.repository.model.exchange.JPart;
import com.devikapps.vaikaparts.repository.model.user.JResearcher;
import com.devikapps.vaikaparts.repository.model.user.JSeller;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;

class ClarificationRepositoryIT extends FacadeIT {
  @Autowired private ClarificationThreadRepository threadRepository;
  @Autowired private ClarificationMessageRepository messageRepository;
  @Autowired private UserRepository userRepository;
  @Autowired private DemandRepository demandRepository;
  @Autowired private OfferRepository offerRepository;
  @Autowired private ClarificationThreadCreationService threadCreationService;

  @Test
  void enforces_one_thread_per_demand_and_seller_and_allows_null_offer() {
    var researcher = researcher("clarification-researcher");
    var seller = seller("clarification-seller");
    var demand = demand("clarification-demand", researcher);
    var first = thread("clarification-thread-1", demand, seller, researcher, null);
    threadRepository.saveAndFlush(first);

    assertEquals(first, threadRepository.findByDemandIdAndSellerId(demand.getId(), seller.getId()).orElseThrow());
    assertNull(threadRepository.findById(first.getId()).orElseThrow().getOffer());
    assertThrows(
        DataIntegrityViolationException.class,
        () -> threadRepository.saveAndFlush(thread("clarification-thread-2", demand, seller, researcher, null)));
  }

  @Test
  void returns_messages_in_chronological_order() {
    var researcher = researcher("chronological-researcher");
    var seller = seller("chronological-seller");
    var demand = demand("chronological-demand", researcher);
    var thread = thread("chronological-thread", demand, seller, researcher, null);
    threadRepository.saveAndFlush(thread);
    messageRepository.save(message("chronological-later", thread, seller.getId(), ClarificationTopic.OTHER, "later", 2));
    messageRepository.save(message("chronological-earlier", thread, researcher.getId(), ClarificationTopic.OTHER, "earlier", 1));
    messageRepository.flush();

    var messages = messageRepository.findByThreadIdOrderByCreatedAtAsc(thread.getId(), org.springframework.data.domain.PageRequest.of(0, 10));
    assertEquals("chronological-earlier", messages.getContent().get(0).getId());
    assertEquals("chronological-later", messages.getContent().get(1).getId());
  }

  @Test
  void associates_later_offer_and_rejects_offer_from_another_pair() {
    var researcher = researcher("association-researcher");
    var seller = seller("association-seller");
    var demand = demand("association-demand", researcher);
    var offer = offer("association-offer", demand, seller);
    var thread = thread("association-thread", demand, seller, researcher, null);
    threadRepository.saveAndFlush(thread);

    thread.setOffer(offer);
    threadRepository.saveAndFlush(thread);
    assertEquals(offer.getId(), threadRepository.findById(thread.getId()).orElseThrow().getOffer().getId());

    var otherSeller = seller("association-other-seller");
    var otherOffer = offer("association-other-offer", demand, otherSeller);
    thread.setOffer(otherOffer);
    assertThrows(DataIntegrityViolationException.class, () -> threadRepository.saveAndFlush(thread));
  }

  @Test
  void loads_demand_part_photo_when_loading_thread_response_relations() {
    var researcher = researcher("response-relations-researcher");
    var seller = seller("response-relations-seller");
    var demand = demand("response-relations-demand", researcher);
    var part =
        JPart.builder()
            .id("response-relations-part")
            .partName("Alternator")
            .imageBuckets(List.of("alternator-photo"))
            .demand(demand)
            .build();
    demand.setPart(part);
    demandRepository.saveAndFlush(demand);
    var offer = offer("response-relations-offer", demand, seller);
    var thread = thread("response-relations-thread", demand, seller, researcher, offer);
    threadRepository.saveAndFlush(thread);

    var loaded = threadRepository.findByIdWithResponseRelations(thread.getId()).orElseThrow();

    assertEquals("alternator-photo", loaded.getDemand().getPart().getImageBuckets().getFirst());
  }

  @Test
  void serializes_concurrent_offer_thread_creation_to_one_thread() throws Exception {
    var suffix = java.util.UUID.randomUUID().toString();
    var researcher = researcher("concurrent-researcher-" + suffix);
    var seller = seller("concurrent-seller-" + suffix);
    var demand = demand("concurrent-demand-" + suffix, researcher);
    var offer = offer("concurrent-offer-" + suffix, demand, seller);
    var executor = Executors.newFixedThreadPool(2);
    try {
      var start = new java.util.concurrent.CountDownLatch(1);
      var first =
          executor.submit(
              () -> {
                start.await();
                return threadCreationService.findOrCreate(offer);
              });
      var second =
          executor.submit(
              () -> {
                start.await();
                return threadCreationService.findOrCreate(offer);
              });
      start.countDown();

      var firstThread = first.get(20, TimeUnit.SECONDS);
      var secondThread = second.get(20, TimeUnit.SECONDS);
      assertEquals(firstThread.getId(), secondThread.getId());
      assertEquals(
          firstThread.getId(),
          threadRepository.findByDemandIdAndSellerId(demand.getId(), seller.getId()).orElseThrow().getId());
    } finally {
      executor.shutdownNow();
    }
  }

  private JClarificationMessage message(String id, JClarificationThread thread, String senderId, ClarificationTopic topic, String body, int seconds) {
    var sender = userRepository.getReferenceById(senderId);
    return JClarificationMessage.builder().id(id).thread(thread).sender(sender).topic(topic).body(body)
        .createdAt(LocalDateTime.of(2026, 1, 1, 0, 0, seconds)).build();
  }

  private JClarificationThread thread(String id, JDemand demand, JSeller seller, JResearcher researcher, JOffer offer) {
    var now = LocalDateTime.now();
    return JClarificationThread.builder().id(id).demand(demand).seller(seller).researcher(researcher).offer(offer)
        .createdAt(now).updatedAt(now).build();
  }

  private JDemand demand(String id, JResearcher researcher) {
    return demandRepository.saveAndFlush(JDemand.builder().id(id).researcher(researcher).description("demand")
        .status(PUBLISHED).createdAt(LocalDateTime.now()).updatedAt(LocalDateTime.now()).build());
  }

  private JResearcher researcher(String id) {
    var now = OffsetDateTime.now();
    return userRepository.saveAndFlush(JResearcher.builder().id(id).supabaseUserId(id + "-supabase").name(id)
        .email(id + "@example.com").phoneNumber("+261340000001").userType(RESEARCHER).status(ENABLED)
        .createdAt(now).updatedAt(now).build());
  }

  private JOffer offer(String id, JDemand demand, JSeller seller) {
    return offerRepository.saveAndFlush(JOffer.builder().id(id).demand(demand).seller(seller)
        .description("offer").status(PUBLISHED).createdAt(LocalDateTime.now()).updatedAt(LocalDateTime.now()).build());
  }

  private JSeller seller(String id) {
    var now = OffsetDateTime.now();
    return userRepository.saveAndFlush(JSeller.builder().id(id).supabaseUserId(id + "-supabase").name(id)
        .email(id + "@example.com").phoneNumber("+261340000002").garageName(id).userType(SELLER).status(ENABLED)
        .createdAt(now).updatedAt(now).build());
  }
}
