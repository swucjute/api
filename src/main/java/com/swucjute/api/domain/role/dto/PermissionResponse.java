package com.swucjute.api.domain.role.dto;

import com.swucjute.api.global.security.authz.Permission;

public record PermissionResponse(Permission code, String label, String description) {
  public static PermissionResponse of(Permission p) {
    return new PermissionResponse(p, p.getLabel(), p.getDescription());
  }
}
