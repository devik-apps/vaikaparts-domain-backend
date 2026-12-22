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

  Page<JClarificationThread> findBySellerIdOrResearcherIdOrderByUpdatedAtDesc(
      String sellerId, String researcherId, Pageable pageable);

  @Query("""
      select thread from JClarificationThread thread
      where thread.id = :threadId
        and (thread.seller.id = :userId or thread.researcher.id = :userId)
      """)
  Optional<JClarificationThread> findForParticipant(
      @Param("threadId") String threadId, @Param("userId") String userId);
}
