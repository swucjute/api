package com.swucjute.api.domain.platformactivity.repository;

import com.swucjute.api.domain.platformactivity.entity.PlatformActivity;
import com.swucjute.api.domain.platformactivity.entity.PlatformActivityLike;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PlatformActivityLikeRepository extends JpaRepository<PlatformActivityLike, Long> {

  List<PlatformActivityLike> findByActivity(PlatformActivity activity);

  Optional<PlatformActivityLike> findByActivityIdAndMemberId(Long activityId, Long memberId);

  boolean existsByActivityIdAndMemberId(Long activityId, Long memberId);

  /** 주어진 게시글 중 해당 회원이 좋아요한 게시글 ID 목록 (목록 조회 시 N+1 방지용). */
  @Query(
      "select l.activity.id from PlatformActivityLike l"
          + " where l.member.id = :memberId and l.activity.id in :activityIds")
  List<Long> findLikedActivityIds(
      @Param("memberId") Long memberId, @Param("activityIds") Collection<Long> activityIds);
}
