package com.swucjute.api.domain.role.dto;

import com.swucjute.api.domain.role.entity.Role;
import com.swucjute.api.global.security.authz.Permission;
import java.util.List;

public record RoleResponse(
    Long roleId,
    String code,
    String name,
    String description,
    boolean protectedRole,
    boolean builtIn,
    List<Permission> permissions,
    long activeMemberCount) {

  public static RoleResponse of(Role role, long activeMemberCount) {
    return new RoleResponse(
        role.getId(),
        role.getCode(),
        role.getName(),
        role.getDescription(),
        role.isProtectedRole(),
        role.isBuiltIn(),
        role.permissionSet().stream().sorted().toList(),
        activeMemberCount);
  }
}
