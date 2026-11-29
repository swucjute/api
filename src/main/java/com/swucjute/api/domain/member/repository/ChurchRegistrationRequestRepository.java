package com.swucjute.api.domain.member.repository;

import com.swucjute.api.domain.member.entity.ChurchRegistrationRequest;
import com.swucjute.api.domain.member.entity.ChurchRegistrationStatus;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ChurchRegistrationRequestRepository
    extends JpaRepository<ChurchRegistrationRequest, Long> {

  Optional<ChurchRegistrationRequest> findFirstByMemberIdOrderByIdDesc(Long memberId);

  Optional<ChurchRegistrationRequest> findFirstByMemberIdAndStatusOrderByIdDesc(
      Long memberId, ChurchRegistrationStatus status);

  boolean existsByPendingMemberId(Long memberId);

  @EntityGraph(attributePaths = "member")
  Page<ChurchRegistrationRequest> findByStatus(ChurchRegistrationStatus status, Pageable pageable);

  /** 승인·거절·취소 동시 처리 방지용 행 잠금. */
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select r from ChurchRegistrationRequest r where r.id = :id")
  Optional<ChurchRegistrationRequest> lockById(@Param("id") Long id);
}
