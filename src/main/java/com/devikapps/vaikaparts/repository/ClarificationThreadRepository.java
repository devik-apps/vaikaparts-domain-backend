package com.devikapps.vaikaparts.repository;

import com.devikapps.vaikaparts.repository.model.clarification.JClarificationThread;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ClarificationThreadRepository extends JpaRepository<JClarificationThread, String> {
  Optional<JClarificationThread> findByDemandIdAndSellerId(String demandId, String sellerId);

  @Query(
      """
      select distinct thread from JClarificationThread thread
      left join fetch thread.demand demand
      left join fetch demand.part part
      left join fetch part.imageBuckets
      left join fetch thread.offer
      left join fetch thread.seller
      left join fetch thread.researcher
      where thread.id = :threadId
      """)
  Optional<JClarificationThread> findByIdWithResponseRelations(@Param("threadId") String threadId);

  Page<JClarificationThread> findBySellerIdOrResearcherIdOrderByUpdatedAtDesc(
      String sellerId, String researcherId, Pageable pageable);

  @Query(
      """
      select thread from JClarificationThread thread
      where thread.id = :threadId
        and (thread.seller.id = :userId or thread.researcher.id = :userId)
      """)
  Optional<JClarificationThread> findForParticipant(
      @Param("threadId") String threadId, @Param("userId") String userId);
}
