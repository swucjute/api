package com.swucjute.api.domain.role.dto;

import com.swucjute.api.domain.role.entity.AuthzAuditLog;
import java.time.LocalDateTime;

public record AuthzAuditLogResponse(
    Long id,
    Long actorMemberId,
    AuthzAuditLog.Action action,
    Long targetMemberId,
    String roleCode,
    String detail,
    LocalDateTime createdAt) {

  public static AuthzAuditLogResponse of(AuthzAuditLog l) {
    return new AuthzAuditLogResponse(
        l.getId(),
        l.getActorMemberId(),
        l.getAction(),
        l.getTargetMemberId(),
        l.getRoleCode(),
        l.getDetail(),
        l.getCreatedAt());
  }
}
