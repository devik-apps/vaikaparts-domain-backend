package com.devikapps.vaikaparts.repository;

import com.devikapps.vaikaparts.endpoint.rest.controller.model.ResearcherContactUnlockSummaryResponse;
import com.devikapps.vaikaparts.model.classifier.ContactUnlockStatus;
import com.devikapps.vaikaparts.repository.model.exchange.JContactUnlock;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface ContactUnlockRepository
    extends JpaRepository<JContactUnlock, String>, JpaSpecificationExecutor<JContactUnlock> {

  @Override
  @EntityGraph(attributePaths = {"offer", "offer.partInfo", "buyer", "seller"})
  Page<JContactUnlock> findAll(Specification<JContactUnlock> spec, Pageable pageable);

  @Query(
      """
      SELECT unlock.provider AS provider, unlock.status AS status, COUNT(unlock) AS total
      FROM JContactUnlock unlock
      GROUP BY unlock.provider, unlock.status
      """)
  List<ProviderStatusCount> countGroupedByProviderAndStatus();

  interface ProviderStatusCount {
    String getProvider();

    ContactUnlockStatus getStatus();

    long getTotal();
  }

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("SELECT unlock FROM JContactUnlock unlock WHERE unlock.unlockRequestId = :unlockRequestId")
  Optional<JContactUnlock> findByUnlockRequestIdForUpdate(
      @Param("unlockRequestId") String unlockRequestId);

  Optional<JContactUnlock> findByBuyerIdAndOfferIdAndStatusIn(
      String buyerId, String offerId, Collection<ContactUnlockStatus> statuses);

  Optional<JContactUnlock> findByBuyerIdAndOfferIdAndSellerIdAndStatus(
      String buyerId, String offerId, String sellerId, ContactUnlockStatus status);

  Optional<JContactUnlock> findByUnlockRequestIdAndBuyerIdAndOfferId(
      String unlockRequestId, String buyerId, String offerId);

  @Query(
      """
      SELECT new com.devikapps.vaikaparts.endpoint.rest.controller.model.ResearcherContactUnlockSummaryResponse(
          unlock.offer.demand.id, unlock.offer.id)
      FROM JContactUnlock unlock
      WHERE unlock.buyer.id = :buyerId AND unlock.status = :status
      ORDER BY unlock.createdAt DESC
      """)
  List<ResearcherContactUnlockSummaryResponse> findReleasedContactUnlocksForBuyer(
      @Param("buyerId") String buyerId, @Param("status") ContactUnlockStatus status);

  List<JContactUnlock> findByProviderAndStatusOrderByCreatedAtAsc(
      String provider, ContactUnlockStatus status);

  boolean existsByBuyerIdAndOfferDemandIdAndStatus(
      String buyerId, String demandId, ContactUnlockStatus status);
}
