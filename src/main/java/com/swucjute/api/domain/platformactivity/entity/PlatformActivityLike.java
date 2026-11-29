package com.swucjute.api.domain.platformactivity.entity;

import com.swucjute.api.domain.member.entity.Member;
import com.swucjute.api.global.common.BaseEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(
    name = "platform_activity_likes",
    uniqueConstraints =
        @UniqueConstraint(
            name = "uk_platform_activity_likes_activity_member",
            columnNames = {"activity_id", "member_id"}))
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PlatformActivityLike extends BaseEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(
      name = "activity_id",
      nullable = false,
      foreignKey = @ForeignKey(name = "fk_platform_activity_likes_activity"))
  private PlatformActivity activity;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(
      name = "member_id",
      nullable = false,
      foreignKey = @ForeignKey(name = "fk_platform_activity_likes_member"))
  private Member member;

  public static PlatformActivityLike create(PlatformActivity activity, Member member) {
    PlatformActivityLike like = new PlatformActivityLike();
    like.activity = activity;
    like.member = member;
    return like;
  }
}
