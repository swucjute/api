package com.swucjute.api.domain.platform.repository;

import com.swucjute.api.domain.platform.entity.Platform;
import com.swucjute.api.domain.platform.entity.PlatformApprovalStatus;
import com.swucjute.api.domain.platform.entity.PlatformClosedStatus;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PlatformRepository extends JpaRepository<Platform, Long> {

  /**
   * 플랫폼 목록 검색. approvalStatus/recruiting/operating/closedStatus/keyword는 모두 선택 필터이며, keyword는 제목 또는
   * 내용을 부분 검색한다. 삭제된 플랫폼(deletedAt이 있는)은 제외한다.
   *
   * <p>공개 범위: 승인(APPROVED)된 플랫폼은 누구나, 대기·반려는 제안자 본인(viewerId)과 승인 권한자(canReview)만 본다.
   */
  @Query(
      value =
          """
          select p from Platform p
          where p.deletedAt is null
            and (:approvalStatus is null or p.approvalStatus = :approvalStatus)
            and (:recruiting is null or p.recruiting = :recruiting)
            and (:operating is null or p.operating = :operating)
            and (:closedStatus is null or p.closedStatus = :closedStatus)
            and (:keyword is null
                 or p.title like concat('%', :keyword, '%')
                 or p.content like concat('%', :keyword, '%'))
            and (:canReview = true
                 or p.approvalStatus = com.swucjute.api.domain.platform.entity.PlatformApprovalStatus.APPROVED
                 or p.ownerMember.id = :viewerId)
          """,
      countQuery =
          """
          select count(p) from Platform p
          where p.deletedAt is null
            and (:approvalStatus is null or p.approvalStatus = :approvalStatus)
            and (:recruiting is null or p.recruiting = :recruiting)
            and (:operating is null or p.operating = :operating)
            and (:closedStatus is null or p.closedStatus = :closedStatus)
            and (:keyword is null
                 or p.title like concat('%', :keyword, '%')
                 or p.content like concat('%', :keyword, '%'))
            and (:canReview = true
                 or p.approvalStatus = com.swucjute.api.domain.platform.entity.PlatformApprovalStatus.APPROVED
                 or p.ownerMember.id = :viewerId)
          """)
  Page<Platform> searchPlatforms(
      @Param("approvalStatus") PlatformApprovalStatus approvalStatus,
      @Param("recruiting") Boolean recruiting,
      @Param("operating") Boolean operating,
      @Param("closedStatus") PlatformClosedStatus closedStatus,
      @Param("keyword") String keyword,
      @Param("viewerId") Long viewerId,
      @Param("canReview") boolean canReview,
      Pageable pageable);

  Optional<Platform> findByIdAndDeletedAtIsNull(Long id);
}
