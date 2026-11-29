package com.swucjute.api.domain.role.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/** 권한 변경 이력. 수정·삭제하지 않는다(append-only). actor가 null이면 시스템(최초 관리자 지정 등). */
@Getter
@Entity
@Table(
    name = "authz_audit_logs",
    indexes = {
      @Index(name = "idx_authz_audit_logs_target", columnList = "target_member_id,created_at"),
      @Index(name = "idx_authz_audit_logs_created", columnList = "created_at")
    })
@EntityListeners(AuditingEntityListener.class)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AuthzAuditLog {

  public enum Action {
    ROLE_GRANTED,
    ROLE_REVOKED,
    ROLE_CREATED,
    ROLE_PERMISSIONS_CHANGED,
    ROLE_DELETED
  }

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "actor_member_id")
  private Long actorMemberId;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 40, columnDefinition = "varchar(40)")
  private Action action;

  @Column(name = "target_member_id")
  private Long targetMemberId;

  @Column(name = "role_code", length = 50)
  private String roleCode;

  @Column(length = 1000)
  private String detail;

  @CreatedDate
  @Column(name = "created_at", nullable = false, updatable = false)
  private LocalDateTime createdAt;

  public static AuthzAuditLog of(
      Long actorMemberId, Action action, Long targetMemberId, String roleCode, String detail) {
    AuthzAuditLog log = new AuthzAuditLog();
    log.actorMemberId = actorMemberId;
    log.action = action;
    log.targetMemberId = targetMemberId;
    log.roleCode = roleCode;
    log.detail = detail;
    return log;
  }
}
