package com.swucjute.api.domain.platformactivity.entity;

import com.swucjute.api.domain.member.entity.Member;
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

@Getter
@Entity
@Table(
    name = "platform_activity_comments",
    indexes =
        @Index(
            name = "idx_platform_activity_comments_activity",
            columnList = "activity_id,deleted_at"))
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PlatformActivityComment extends BaseEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(
      name = "activity_id",
      nullable = false,
      foreignKey = @ForeignKey(name = "fk_platform_activity_comments_activity"))
  private PlatformActivity activity;

  /** 작성자. */
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(
      name = "member_id",
      nullable = false,
      foreignKey = @ForeignKey(name = "fk_platform_activity_comments_member"))
  private Member member;

  @Column(nullable = false, length = 500)
  private String content;

  @Column(name = "deleted_at")
  private LocalDateTime deletedAt;

  public static PlatformActivityComment create(
      PlatformActivity activity, Member member, String content) {
    PlatformActivityComment comment = new PlatformActivityComment();
    comment.activity = activity;
    comment.member = member;
    comment.content = content;
    return comment;
  }

  public void update(String content) {
    this.content = content;
  }

  public void softDelete(LocalDateTime deletedAt) {
    this.deletedAt = deletedAt;
  }
}
