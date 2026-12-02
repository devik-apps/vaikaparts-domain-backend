package com.devikapps.vaikaparts.repository;

import com.devikapps.vaikaparts.repository.model.exchange.JCatalogItem;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LockedCatalogItemRepository extends JpaRepository<JCatalogItem, String> {
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select i from JCatalogItem i where i.id = :id")
  Optional<JCatalogItem> findLocked(@Param("id") String id);
}
