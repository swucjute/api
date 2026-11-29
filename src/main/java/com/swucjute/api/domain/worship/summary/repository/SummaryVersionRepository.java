package com.swucjute.api.domain.worship.summary.repository;

import com.swucjute.api.domain.worship.summary.*;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SummaryVersionRepository extends JpaRepository<SummaryVersion, String> {
  Page<SummaryVersion> findByWorshipIdOrderByCreatedAtDesc(Long worshipId, Pageable page);

  boolean existsByWorshipId(Long worshipId);
}
