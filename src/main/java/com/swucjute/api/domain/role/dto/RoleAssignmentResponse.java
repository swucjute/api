package com.swucjute.api.domain.role.dto;

import com.swucjute.api.domain.role.entity.RoleAssignment;
import com.swucjute.api.domain.role.entity.RoleScope;
import java.time.LocalDateTime;

public record RoleAssignmentResponse(
    Long assignmentId,
    Long memberId,
    String roleCode,
    String roleName,
    RoleScope scopeType,
    Long scopeId,
    LocalDateTime grantedAt,
    LocalDateTime expiresAt) {

  public static RoleAssignmentResponse of(RoleAssignment a) {
    return new RoleAssignmentResponse(
        a.getId(),
        a.getMember().getId(),
        a.getRole().getCode(),
        a.getRole().getName(),
        a.getScopeType(),
        a.getScopeId(),
        a.getCreatedAt(),
        a.getExpiresAt());
  }
}
