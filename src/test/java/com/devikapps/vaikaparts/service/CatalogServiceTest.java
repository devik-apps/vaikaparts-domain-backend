package com.devikapps.vaikaparts.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.devikapps.vaikaparts.exception.ResourceNotFoundException;
import com.devikapps.vaikaparts.file.BucketComponent;
import com.devikapps.vaikaparts.model.classifier.PostStatus;
import com.devikapps.vaikaparts.model.classifier.UserStatus;
import com.devikapps.vaikaparts.repository.CatalogRepository;
import com.devikapps.vaikaparts.repository.model.exchange.JCatalogItem;
import com.devikapps.vaikaparts.repository.model.user.JSeller;
import com.devikapps.vaikaparts.service.util.ImageUploader;
import com.devikapps.vaikaparts.service.util.Paginator;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class CatalogServiceTest {
  private final CatalogRepository repository = mock(CatalogRepository.class);
  private final UserService users = mock(UserService.class);
  private final CatalogService service =
      new CatalogService(
          repository,
          users,
          mock(ImageUploader.class),
          mock(BucketComponent.class),
          new Paginator());

  private JCatalogItem item(PostStatus status, String sellerId) {
    var item = new JCatalogItem();
    item.setId("item");
    item.setStatus(status);
    item.setSeller(
        JSeller.builder().id(sellerId).status(UserStatus.ENABLED).garageName("Garage").build());
    return item;
  }

  @Test
  void draftAndDisabledSellerAreNotPublic() {
    var item = item(PostStatus.DRAFT, "seller");
    when(repository.findById("item")).thenReturn(Optional.of(item));
    assertThrows(ResourceNotFoundException.class, () -> service.publicDetail("item"));
    item.setStatus(PostStatus.PUBLISHED);
    item.getSeller().setStatus(UserStatus.SUSPENDED);
    assertThrows(ResourceNotFoundException.class, () -> service.publicDetail("item"));
  }

  @Test
  void otherSellerCannotChangePublication() {
    when(users.getCurrentSeller()).thenReturn(JSeller.builder().id("other").build());
    when(repository.findById("item")).thenReturn(Optional.of(item(PostStatus.PUBLISHED, "seller")));
    assertThrows(
        ResourceNotFoundException.class, () -> service.status("item", PostStatus.SUSPENDED));
    verify(repository, never()).save(any());
  }

  @Test
  void sellerCannotRepublishManagerSuspension() {
    var item = item(PostStatus.SUSPENDED, "seller");
    item.setManagerSuspended(true);
    when(users.getCurrentSeller()).thenReturn(item.getSeller());
    when(repository.findById("item")).thenReturn(Optional.of(item));
    assertThrows(IllegalStateException.class, () -> service.status("item", PostStatus.PUBLISHED));
    verify(repository, never()).save(any());
  }

  @Test
  void sellerCanMarkItemSold() {
    var item = item(PostStatus.PUBLISHED, "seller");
    when(users.getCurrentSeller()).thenReturn(item.getSeller());
    when(repository.findById("item")).thenReturn(Optional.of(item));
    when(repository.save(item)).thenReturn(item);
    assertEquals(PostStatus.SATISFIED, service.status("item", PostStatus.SATISFIED).status());
  }
}
