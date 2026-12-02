package com.devikapps.vaikaparts.service;

import static com.devikapps.vaikaparts.model.classifier.PostStatus.PUBLISHED;
import static com.devikapps.vaikaparts.model.classifier.UserStatus.ENABLED;

import com.devikapps.vaikaparts.endpoint.rest.controller.model.SellerContactResponse;
import com.devikapps.vaikaparts.exception.ResourceNotFoundException;
import com.devikapps.vaikaparts.repository.CatalogContactUnlockRepository;
import com.devikapps.vaikaparts.repository.LockedCatalogItemRepository;
import com.devikapps.vaikaparts.repository.model.exchange.JCatalogContactUnlock;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CatalogFreeContactService {
  private final LockedCatalogItemRepository items;
  private final CatalogContactUnlockRepository unlocks;
  private final UserService users;
  private final boolean paymentEnabled;

  public CatalogFreeContactService(
      LockedCatalogItemRepository items,
      CatalogContactUnlockRepository unlocks,
      UserService users,
      @Value("${contact-unlock.payment-enabled:true}") boolean paymentEnabled) {
    this.items = items;
    this.unlocks = unlocks;
    this.users = users;
    this.paymentEnabled = paymentEnabled;
  }

  @Transactional
  public void unlock(String itemId) {
    if (paymentEnabled) {
      throw new IllegalStateException("Free contact unlocks are disabled");
    }
    var buyer = users.getCurrentResearcher();
    var item =
        items
            .findLocked(itemId)
            .orElseThrow(() -> new ResourceNotFoundException("Catalog item not found"));
    if (item.getStatus() != PUBLISHED || item.getSeller().getStatus() != ENABLED) {
      throw new ResourceNotFoundException("Catalog item not found");
    }
    if (unlocks.findByItemIdAndBuyerId(itemId, buyer.getId()).isPresent()) return;
    var unlock = new JCatalogContactUnlock();
    unlock.setId(UUID.randomUUID().toString());
    unlock.setItem(item);
    unlock.setBuyer(buyer);
    unlock.setCreatedAt(OffsetDateTime.now());
    unlocks.save(unlock);
  }

  @Transactional(readOnly = true)
  public SellerContactResponse contact(String itemId) {
    if (paymentEnabled) {
      throw new IllegalStateException("Free contact unlocks are disabled");
    }
    var buyer = users.getCurrentResearcher();
    var unlock =
        unlocks
            .findByItemIdAndBuyerId(itemId, buyer.getId())
            .orElseThrow(() -> new ResourceNotFoundException("Released contact unlock not found"));
    var seller = unlock.getItem().getSeller();
    if (seller.getStatus() != ENABLED) {
      throw new ResourceNotFoundException("Released contact unlock not found");
    }
    return new SellerContactResponse(seller.getName(), seller.getPhoneNumber(), seller.getEmail());
  }
}
