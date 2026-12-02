package com.devikapps.vaikaparts.service;

import static com.devikapps.vaikaparts.model.classifier.PostStatus.PUBLISHED;
import static com.devikapps.vaikaparts.model.classifier.PostStatus.SUSPENDED;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.devikapps.vaikaparts.exception.ResourceNotFoundException;
import com.devikapps.vaikaparts.repository.CatalogContactUnlockRepository;
import com.devikapps.vaikaparts.repository.LockedCatalogItemRepository;
import com.devikapps.vaikaparts.repository.model.exchange.JCatalogContactUnlock;
import com.devikapps.vaikaparts.repository.model.exchange.JCatalogItem;
import com.devikapps.vaikaparts.repository.model.user.JResearcher;
import com.devikapps.vaikaparts.repository.model.user.JSeller;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class CatalogFreeContactServiceTest {
  private final LockedCatalogItemRepository items = mock(LockedCatalogItemRepository.class);
  private final CatalogContactUnlockRepository unlocks = mock(CatalogContactUnlockRepository.class);
  private final UserService users = mock(UserService.class);

  @Test
  void paymentEnabledBlocksCreationAndReadingEvenAfterSwitch() {
    var service = new CatalogFreeContactService(items, unlocks, users, true);

    assertThrows(IllegalStateException.class, () -> service.unlock("item"));
    assertThrows(IllegalStateException.class, () -> service.contact("item"));
    verifyNoInteractions(items, unlocks, users);
  }

  @Test
  void freeContactRequiresAnExistingUnlock() {
    var service = new CatalogFreeContactService(items, unlocks, users, false);
    var buyer = new JResearcher();
    buyer.setId("buyer");
    when(users.getCurrentResearcher()).thenReturn(buyer);
    when(unlocks.findByItemIdAndBuyerId("item", "buyer")).thenReturn(Optional.empty());

    assertThrows(ResourceNotFoundException.class, () -> service.contact("item"));
  }

  @Test
  void unlockedBuyerCanReadSellerContact() {
    var service = new CatalogFreeContactService(items, unlocks, users, false);
    var buyer = new JResearcher();
    buyer.setId("buyer");
    var seller = new JSeller();
    seller.setStatus(com.devikapps.vaikaparts.model.classifier.UserStatus.ENABLED);
    seller.setName("Seller");
    seller.setPhoneNumber("0340000000");
    seller.setEmail("seller@example.com");
    var item = new JCatalogItem();
    item.setSeller(seller);
    var unlock = new JCatalogContactUnlock();
    unlock.setItem(item);
    when(users.getCurrentResearcher()).thenReturn(buyer);
    when(unlocks.findByItemIdAndBuyerId("item", "buyer")).thenReturn(Optional.of(unlock));

    assertEquals("0340000000", service.contact("item").phoneNumber());
  }

  @Test
  void onlyPublishedItemsCanBeUnlocked() {
    var service = new CatalogFreeContactService(items, unlocks, users, false);
    var buyer = new JResearcher();
    buyer.setId("buyer");
    var item = new JCatalogItem();
    item.setStatus(SUSPENDED);
    when(users.getCurrentResearcher()).thenReturn(buyer);
    when(items.findLocked("item")).thenReturn(Optional.of(item));

    assertThrows(ResourceNotFoundException.class, () -> service.unlock("item"));
    verify(unlocks, never()).save(any());
  }

  @Test
  void freeUnlockIsIdempotent() {
    var service = new CatalogFreeContactService(items, unlocks, users, false);
    var buyer = new JResearcher();
    buyer.setId("buyer");
    var item = new JCatalogItem();
    item.setStatus(PUBLISHED);
    var seller = new JSeller();
    seller.setStatus(com.devikapps.vaikaparts.model.classifier.UserStatus.ENABLED);
    item.setSeller(seller);
    when(users.getCurrentResearcher()).thenReturn(buyer);
    when(items.findLocked("item")).thenReturn(Optional.of(item));
    when(unlocks.findByItemIdAndBuyerId("item", "buyer"))
        .thenReturn(Optional.of(new JCatalogContactUnlock()));

    service.unlock("item");
    verify(unlocks, never()).save(any());
  }

  @Test
  void contactIsHiddenWhenSellerIsDisabled() {
    var service = new CatalogFreeContactService(items, unlocks, users, false);
    var buyer = new JResearcher();
    buyer.setId("buyer");
    var seller = new JSeller();
    var item = new JCatalogItem();
    item.setSeller(seller);
    var unlock = new JCatalogContactUnlock();
    unlock.setItem(item);
    when(users.getCurrentResearcher()).thenReturn(buyer);
    when(unlocks.findByItemIdAndBuyerId("item", "buyer")).thenReturn(Optional.of(unlock));

    assertThrows(ResourceNotFoundException.class, () -> service.contact("item"));
  }
}
