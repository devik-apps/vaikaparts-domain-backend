package com.devikapps.vaikaparts.service;

import static com.devikapps.vaikaparts.model.classifier.ContactUnlockCategory.FREE;
import static com.devikapps.vaikaparts.model.classifier.ContactUnlockCategory.MANUAL;
import static com.devikapps.vaikaparts.model.classifier.ContactUnlockCategory.PAID;
import static com.devikapps.vaikaparts.model.classifier.ContactUnlockStatus.PENDING;
import static com.devikapps.vaikaparts.model.classifier.ContactUnlockStatus.PENDING_MANUAL_REVIEW;
import static com.devikapps.vaikaparts.model.classifier.ContactUnlockStatus.RELEASED;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.devikapps.vaikaparts.model.classifier.ContactUnlockCategory;
import com.devikapps.vaikaparts.repository.ContactUnlockRepository;
import com.devikapps.vaikaparts.repository.model.exchange.JContactUnlock;
import com.devikapps.vaikaparts.repository.model.exchange.JOffer;
import com.devikapps.vaikaparts.repository.model.exchange.JPartInfo;
import com.devikapps.vaikaparts.repository.model.user.JManager;
import com.devikapps.vaikaparts.repository.model.user.JResearcher;
import com.devikapps.vaikaparts.repository.model.user.JSeller;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

@ExtendWith(MockitoExtension.class)
class AdminContactUnlockServiceTest {

  @Mock private ContactUnlockRepository repository;
  @Mock private UserService userService;

  private AdminContactUnlockService service;

  @BeforeEach
  void setUp() {
    service = new AdminContactUnlockService(repository, userService, new BigDecimal("3000"));
    lenient()
        .when(userService.getCurrentManager())
        .thenReturn(JManager.builder().id("manager-id").build());
  }

  @Test
  void shouldMapProvidersToCategories() {
    assertEquals(MANUAL, ContactUnlockCategory.fromProvider("MANUAL_ORANGE_MONEY"));
    assertEquals(FREE, ContactUnlockCategory.fromProvider("FREE"));
    assertEquals(PAID, ContactUnlockCategory.fromProvider("PAPI"));
    assertEquals(PAID, ContactUnlockCategory.fromProvider("VANILLA_PAY"));
    assertEquals(PAID, ContactUnlockCategory.fromProvider("UNKNOWN_PROVIDER"));
  }

  @Test
  void shouldReturnZeroStatsOnEmptyTable() {
    when(repository.countGroupedByProviderAndStatus()).thenReturn(List.of());

    var stats = service.stats();

    assertEquals(0, stats.releasedTotal());
    assertEquals(0, stats.releasedManual());
    assertEquals(0, stats.releasedPaid());
    assertEquals(0, stats.releasedFree());
    assertEquals(0, stats.pendingManualReview());
    assertEquals(0, stats.pendingPayment());
    assertEquals(0, stats.failed());
    assertEquals(0, stats.expired());
    assertEquals(0, stats.totalRequests());
  }

  @Test
  void shouldAggregateStatsAndExcludeNonReleasedFromReleasedCounters() {
    when(repository.countGroupedByProviderAndStatus())
        .thenReturn(
            List.of(
                row("MANUAL_ORANGE_MONEY", RELEASED, 2),
                row("MANUAL_ORANGE_MONEY", PENDING_MANUAL_REVIEW, 3),
                row("MANUAL_ORANGE_MONEY", PENDING, 1),
                row("PAPI", RELEASED, 4),
                row("VANILLA_PAY", RELEASED, 5),
                row("VANILLA_PAY", PENDING, 2),
                row("FREE", RELEASED, 6),
                row("FREE", RELEASED, 1),
                row(
                    "PAPI",
                    com.devikapps.vaikaparts.model.classifier.ContactUnlockStatus.FAILED,
                    7)));

    var stats = service.stats();

    assertEquals(2, stats.releasedManual());
    assertEquals(9, stats.releasedPaid());
    assertEquals(7, stats.releasedFree());
    assertEquals(18, stats.releasedTotal());
    assertEquals(3, stats.pendingManualReview());
    assertEquals(3, stats.pendingPayment());
    assertEquals(7, stats.failed());
    assertEquals(0, stats.expired());
    assertEquals(31, stats.totalRequests());
  }

  @Test
  void shouldMapListResponseWithAmountDueByCategory() {
    var unlock =
        unlock("unlock-1", "MANUAL_ORANGE_MONEY", PENDING_MANUAL_REVIEW, new BigDecimal("3500"));
    when(repository.findAll(
            any(org.springframework.data.jpa.domain.Specification.class), any(Pageable.class)))
        .thenReturn(new PageImpl<>(List.of(unlock)));

    var page = service.list(null, null, null, null, null, null, null, null);

    assertEquals(1, page.getTotalElements());
    var row = page.getContent().getFirst();
    assertEquals("unlock-1", row.unlockRequestId());
    assertEquals(MANUAL, row.category());
    assertEquals(PENDING_MANUAL_REVIEW, row.status());
    assertEquals(new BigDecimal("3000"), row.amountDue());
    assertEquals("offer-1", row.offerId());
    assertEquals("Plaquettes", row.offerTitle());
    assertEquals(150.0, row.offerPrice());
    assertEquals("Buyer", row.buyerName());
    assertEquals("0321111111", row.buyerPhoneNumber());
    assertEquals("Seller", row.sellerName());
  }

  @Test
  void shouldDefaultPaginationToPageZeroSizeTwentyAndStableSort() {
    when(repository.findAll(
            any(org.springframework.data.jpa.domain.Specification.class), any(Pageable.class)))
        .thenReturn(new PageImpl<>(List.of()));

    service.list(null, null, null, null, null, null, null, null);

    var captor = ArgumentCaptor.forClass(Pageable.class);
    verify(repository)
        .findAll(any(org.springframework.data.jpa.domain.Specification.class), captor.capture());
    var pageable = captor.getValue();
    assertEquals(0, pageable.getPageNumber());
    assertEquals(20, pageable.getPageSize());
    assertEquals("createdAt: DESC,unlockRequestId: ASC", pageable.getSort().toString());
  }

  @Test
  void shouldRejectInvalidPaginationAndDates() {
    assertThrows(
        IllegalArgumentException.class,
        () -> service.list(-1, 20, null, null, null, null, null, null));
    assertThrows(
        IllegalArgumentException.class,
        () -> service.list(0, 0, null, null, null, null, null, null));
    assertThrows(
        IllegalArgumentException.class,
        () -> service.list(0, 101, null, null, null, null, null, null));
    var now = OffsetDateTime.now();
    assertThrows(
        IllegalArgumentException.class,
        () -> service.list(0, 20, null, null, null, null, now, now.minusDays(1)));
  }

  @Test
  void shouldReturnEmptyPageWhenNoRowsMatch() {
    when(repository.findAll(
            any(org.springframework.data.jpa.domain.Specification.class), any(Pageable.class)))
        .thenReturn(new PageImpl<>(List.of()));

    var page = service.list(0, 20, FREE, RELEASED, "FREE", "zzz", null, null);

    assertTrue(page.getContent().isEmpty());
    assertEquals(0, page.getTotalElements());
  }

  private ContactUnlockRepository.ProviderStatusCount row(
      String provider,
      com.devikapps.vaikaparts.model.classifier.ContactUnlockStatus status,
      long total) {
    return new ContactUnlockRepository.ProviderStatusCount() {
      @Override
      public String getProvider() {
        return provider;
      }

      @Override
      public com.devikapps.vaikaparts.model.classifier.ContactUnlockStatus getStatus() {
        return status;
      }

      @Override
      public long getTotal() {
        return total;
      }
    };
  }

  private JContactUnlock unlock(
      String id,
      String provider,
      com.devikapps.vaikaparts.model.classifier.ContactUnlockStatus status,
      BigDecimal paymentAmount) {
    var buyer =
        JResearcher.builder().id("buyer-id").name("Buyer").phoneNumber("0321111111").build();
    var seller = JSeller.builder().id("seller-id").name("Seller").build();
    var partInfo = JPartInfo.builder().id("part-info").partName("Plaquettes").price(150.0).build();
    var offer = JOffer.builder().id("offer-1").seller(seller).partInfo(partInfo).build();
    partInfo.setOffer(offer);
    return JContactUnlock.builder()
        .unlockRequestId(id)
        .offer(offer)
        .buyer(buyer)
        .seller(seller)
        .provider(provider)
        .status(status)
        .paymentAmount(paymentAmount)
        .createdAt(OffsetDateTime.now())
        .build();
  }
}
