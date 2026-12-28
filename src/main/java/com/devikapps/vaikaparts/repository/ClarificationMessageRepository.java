package com.devikapps.vaikaparts.repository;

import com.devikapps.vaikaparts.repository.model.clarification.JClarificationMessage;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ClarificationMessageRepository
    extends JpaRepository<JClarificationMessage, String> {
  Page<JClarificationMessage> findByThreadIdOrderByCreatedAtAsc(String threadId, Pageable pageable);
}
