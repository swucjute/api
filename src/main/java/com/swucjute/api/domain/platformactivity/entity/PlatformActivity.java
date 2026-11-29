package com.swucjute.api.domain.platformactivity.entity;

import com.swucjute.api.domain.member.entity.Member;
import com.swucjute.api.domain.platform.entity.Platform;
import com.swucjute.api.global.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 플랫폼 활동 기록 게시글. 다른 도메인과 같은 규칙: BaseEntity(created_at/updated_at) + deleted_at 소프트 삭제. */
@Getter
@Entity
@Table(
    name = "platform_activities",
    indexes = {
      @Index(name = "idx_platform_activities_platform", columnList = "platform_id,deleted_at"),
      @Index(name = "idx_platform_activities_member", columnList = "member_id")
    })
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PlatformActivity extends BaseEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(
      name = "platform_id",
      nullable = false,
      foreignKey = @ForeignKey(name = "fk_platform_activities_platform"))
  private Platform platform;

  /** 작성자. */
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(
      name = "member_id",
      nullable = false,
      foreignKey = @ForeignKey(name = "fk_platform_activities_member"))
  private Member member;

  @Column(columnDefinition = "text")
  private String content;

  @Column(name = "image_url", length = 500)
  private String imageUrl;

  @Column(name = "like_count", nullable = false)
  private int likeCount;

  @Column(name = "comment_count", nullable = false)
  private int commentCount;

  @Column(name = "deleted_at")
  private LocalDateTime deletedAt;

  public static PlatformActivity create(
      Platform platform, Member member, String imageUrl, String content) {
    PlatformActivity activity = new PlatformActivity();
    activity.platform = platform;
    activity.member = member;
    activity.imageUrl = imageUrl;
    activity.content = content;
    return activity;
  }

  public void update(String imageUrl, String content) {
    this.imageUrl = imageUrl;
    this.content = content;
  }

  public void softDelete(LocalDateTime deletedAt) {
    this.deletedAt = deletedAt;
  }

  public void increaseLikeCount() {
    this.likeCount++;
  }

  public void decreaseLikeCount() {
    if (this.likeCount > 0) this.likeCount--;
  }

  public void increaseCommentCount() {
    this.commentCount++;
  }

  public void decreaseCommentCount() {
    if (this.commentCount > 0) this.commentCount--;
  }
}
