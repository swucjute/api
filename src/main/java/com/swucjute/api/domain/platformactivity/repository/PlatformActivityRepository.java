package com.swucjute.api.domain.platformactivity.repository;

import com.swucjute.api.domain.platform.entity.PlatformApprovalStatus;
import com.swucjute.api.domain.platformactivity.entity.PlatformActivity;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PlatformActivityRepository extends JpaRepository<PlatformActivity, Long> {

  /** 공개 피드: 승인된 플랫폼의 삭제되지 않은 글. */
  @EntityGraph(attributePaths = "platform")
  Page<PlatformActivity> findByDeletedAtIsNullAndPlatformApprovalStatus(
      PlatformApprovalStatus approvalStatus, Pageable pageable);

  @EntityGraph(attributePaths = "platform")
  Page<PlatformActivity> findByPlatformIdAndDeletedAtIsNullAndPlatformApprovalStatus(
      Long platformId, PlatformApprovalStatus approvalStatus, Pageable pageable);

  Optional<PlatformActivity> findByIdAndDeletedAtIsNull(Long id);

  Optional<PlatformActivity> findByIdAndMemberIdAndDeletedAtIsNull(Long id, Long memberId);
}
