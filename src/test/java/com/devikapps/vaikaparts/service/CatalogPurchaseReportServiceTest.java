package com.devikapps.vaikaparts.service;

import static com.devikapps.vaikaparts.model.classifier.PostStatus.PUBLISHED;
import static com.devikapps.vaikaparts.model.classifier.PostStatus.SATISFIED;
import static com.devikapps.vaikaparts.repository.model.exchange.CatalogPurchaseReportStatus.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.devikapps.vaikaparts.exception.ResourceNotFoundException;
import com.devikapps.vaikaparts.repository.CatalogPurchaseReportRepository;
import com.devikapps.vaikaparts.repository.LockedCatalogItemRepository;
import com.devikapps.vaikaparts.repository.model.exchange.JCatalogItem;
import com.devikapps.vaikaparts.repository.model.exchange.JCatalogPurchaseReport;
import com.devikapps.vaikaparts.repository.model.user.JResearcher;
import com.devikapps.vaikaparts.repository.model.user.JSeller;
import com.devikapps.vaikaparts.service.notification.NotificationService;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CatalogPurchaseReportServiceTest {
  @Mock LockedCatalogItemRepository items;
  @Mock CatalogPurchaseReportRepository reports;
  @Mock UserService users;
  @Mock NotificationService notifications;
  CatalogPurchaseReportService service;
  JCatalogItem item;
  JSeller seller;

  @BeforeEach
  void setUp() {
    service = new CatalogPurchaseReportService(items, reports, users, notifications);
    seller = new JSeller();
    seller.setId("seller");
    seller.setStatus(com.devikapps.vaikaparts.model.classifier.UserStatus.ENABLED);
    item = new JCatalogItem();
    item.setId("item");
    item.setSeller(seller);
    item.setStatus(PUBLISHED);
    when(items.findLocked("item")).thenReturn(Optional.of(item));
  }

  @Test
  void buyerReportDoesNotMarkItemSold() {
    var buyer = new JResearcher();
    buyer.setId("buyer");
    when(users.getCurrentResearcher()).thenReturn(buyer);
    when(reports.findByItemIdAndBuyerId("item", "buyer")).thenReturn(Optional.empty());
    when(reports.save(any())).thenAnswer(call -> call.getArgument(0));

    var result = service.report("item");

    assertEquals(PENDING, result.status());
    assertEquals(PUBLISHED, item.getStatus());
    verify(items, never()).save(any());
    verify(notifications).createAndSendNotification(any());
  }

  @Test
  void repeatedBuyerReportReturnsExisting() {
    var buyer = new JResearcher();
    buyer.setId("buyer");
    var report = new JCatalogPurchaseReport();
    report.setId("report");
    report.setItem(item);
    report.setStatus(PENDING);
    when(users.getCurrentResearcher()).thenReturn(buyer);
    when(reports.findByItemIdAndBuyerId("item", "buyer")).thenReturn(Optional.of(report));

    assertEquals("report", service.report("item").id());
    verify(reports, never()).save(any());
    verifyNoInteractions(notifications);
  }

  @Test
  void onlyOwnerCanReviewReport() {
    var other = new JSeller();
    other.setId("other");
    when(users.getCurrentSeller()).thenReturn(other);

    assertThrows(
        ResourceNotFoundException.class, () -> service.decide("item", "report", CONFIRMED));
    assertEquals(PUBLISHED, item.getStatus());
  }

  @Test
  void sellerCanConfirmSaleAndHideItem() {
    var report = new JCatalogPurchaseReport();
    report.setItem(item);
    report.setStatus(PENDING);
    when(users.getCurrentSeller()).thenReturn(seller);
    when(reports.findByIdAndItemId("report", "item")).thenReturn(Optional.of(report));
    when(reports.save(any())).thenAnswer(call -> call.getArgument(0));

    assertEquals(CONFIRMED, service.decide("item", "report", CONFIRMED).status());
    assertEquals(SATISFIED, item.getStatus());
  }

  @Test
  void sellerCanDismissWithoutHidingItem() {
    var report = new JCatalogPurchaseReport();
    report.setItem(item);
    report.setStatus(PENDING);
    when(users.getCurrentSeller()).thenReturn(seller);
    when(reports.findByIdAndItemId("report", "item")).thenReturn(Optional.of(report));
    when(reports.save(any())).thenAnswer(call -> call.getArgument(0));

    assertEquals(DISMISSED, service.decide("item", "report", DISMISSED).status());
    assertEquals(PUBLISHED, item.getStatus());
  }
}
