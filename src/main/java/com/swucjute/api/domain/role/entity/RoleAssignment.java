package com.swucjute.api.domain.role.entity;

import com.swucjute.api.domain.member.entity.Member;
import com.swucjute.api.global.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 회원에게 부여된 역할. 회수해도 행은 남겨 이력으로 쓴다(revokedAt).
 *
 * <p>{@code activeKey}는 유효한 부여에만 값이 있고 회수되면 null이다. UNIQUE로 같은 회원·역할·범위의 중복 부여를 막는다(NULL은 중복 허용).
 */
@Getter
@Entity
@Table(
    name = "member_roles",
    uniqueConstraints =
        @UniqueConstraint(name = "uk_member_roles_active", columnNames = "active_key"),
    indexes = @Index(name = "idx_member_roles_member", columnList = "member_id,revoked_at"))
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RoleAssignment extends BaseEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(
      name = "member_id",
      nullable = false,
      foreignKey = @ForeignKey(name = "fk_member_roles_member"))
  private Member member;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(
      name = "role_id",
      nullable = false,
      foreignKey = @ForeignKey(name = "fk_member_roles_role"))
  private Role role;

  @Enumerated(EnumType.STRING)
  @Column(name = "scope_type", nullable = false, length = 20, columnDefinition = "varchar(20)")
  private RoleScope scopeType;

  /** CELL 범위일 때 셀 ID. GLOBAL이면 null. */
  @Column(name = "scope_id")
  private Long scopeId;

  @Column(name = "active_key", length = 100)
  private String activeKey;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "granted_by", foreignKey = @ForeignKey(name = "fk_member_roles_granted_by"))
  private Member grantedBy;

  @Column(name = "expires_at")
  private LocalDateTime expiresAt;

  @Column(name = "revoked_at")
  private LocalDateTime revokedAt;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "revoked_by", foreignKey = @ForeignKey(name = "fk_member_roles_revoked_by"))
  private Member revokedBy;

  public static RoleAssignment grant(
      Member member,
      Role role,
      RoleScope scopeType,
      Long scopeId,
      Member grantedBy,
      LocalDateTime expiresAt) {
    RoleAssignment a = new RoleAssignment();
    a.member = member;
    a.role = role;
    a.scopeType = scopeType;
    a.scopeId = scopeType == RoleScope.GLOBAL ? null : scopeId;
    a.grantedBy = grantedBy;
    a.expiresAt = expiresAt;
    a.activeKey = activeKey(member.getId(), role.getId(), scopeType, a.scopeId);
    return a;
  }

  public static String activeKey(Long memberId, Long roleId, RoleScope scopeType, Long scopeId) {
    return memberId + ":" + roleId + ":" + scopeType + ":" + (scopeId == null ? "-" : scopeId);
  }

  public boolean isActive(LocalDateTime now) {
    return revokedAt == null && (expiresAt == null || expiresAt.isAfter(now));
  }

  public void revoke(Member revokedBy, LocalDateTime now) {
    this.revokedAt = now;
    this.revokedBy = revokedBy;
    this.activeKey = null;
  }
}
