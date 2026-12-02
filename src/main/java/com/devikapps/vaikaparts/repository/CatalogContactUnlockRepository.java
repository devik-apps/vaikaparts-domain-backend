package com.devikapps.vaikaparts.repository;

import com.devikapps.vaikaparts.repository.model.exchange.JCatalogContactUnlock;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CatalogContactUnlockRepository
    extends JpaRepository<JCatalogContactUnlock, String> {
  Optional<JCatalogContactUnlock> findByItemIdAndBuyerId(String itemId, String buyerId);
}
