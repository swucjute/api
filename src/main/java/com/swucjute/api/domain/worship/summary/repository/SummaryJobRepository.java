package com.swucjute.api.domain.worship.summary.repository;

import com.swucjute.api.domain.worship.summary.*;
import java.time.Instant;
import java.util.*;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;

public interface SummaryJobRepository extends JpaRepository<SummaryJob, String> {
  @Query("select j.worshipId from SummaryJob j where j.id=:id")
  Long worshipIdOf(String id);

  @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
  @Query("select j from SummaryJob j where j.id=:id")
  Optional<SummaryJob> lockById(String id);

  @Query(
      "select j from SummaryJob j where (j.state in (com.swucjute.api.domain.worship.summary.SummaryJob.State.QUEUED,com.swucjute.api.domain.worship.summary.SummaryJob.State.RETRY_WAIT) and j.nextRunAt <= :now) or (j.state=com.swucjute.api.domain.worship.summary.SummaryJob.State.PROCESSING and j.leaseUntil <= :now) order by j.createdAt")
  List<SummaryJob> findDue(Instant now, Pageable page);

  Page<SummaryJob> findByWorshipIdOrderByCreatedAtDesc(Long worshipId, Pageable page);

  Optional<SummaryJob> findFirstByWorshipIdOrderByCreatedAtDesc(Long worshipId);

  boolean existsByWorshipId(Long worshipId);
}
