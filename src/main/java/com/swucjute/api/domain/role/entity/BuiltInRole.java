package com.swucjute.api.domain.role.entity;

import com.swucjute.api.global.security.authz.Permission;
import java.util.EnumSet;
import java.util.Set;

/**
 * 기본 제공 역할 카탈로그(유일한 정의 위치). 서버 시작 시 DB에 없는 역할만 이 기본 권한으로 만든다 — 이미 있는 역할은 건드리지 않으므로 최고관리자가 편집한 권한이
 * 유지된다.
 *
 * <p>보호 역할(protectedRole)은 API로 권한을 바꿀 수 없고 최고관리자만 부여·회수할 수 있다(D01·D02). 권한이 비어 있는 역할은 정책이 확정되면
 * 최고관리자가 역할 관리 API로 연결한다.
 */
public enum BuiltInRole {
  SUPER_ADMIN("최고관리자", true, EnumSet.allOf(Permission.class)),
  DEVELOPER("개발자", true, EnumSet.noneOf(Permission.class)),
  PASTOR("목회자", false, EnumSet.noneOf(Permission.class)),
  EXECUTIVE("임원", false, EnumSet.noneOf(Permission.class)),
  LEADER("셀 리더", false, EnumSet.noneOf(Permission.class)),
  PLATFORM_TEAM(
      "플랫폼팀", false, EnumSet.of(Permission.PLATFORM_REVIEW, Permission.PLATFORM_MANAGE_ANY)),
  WORSHIP_MANAGER("예배 담당", false, EnumSet.of(Permission.WORSHIP_MANAGE)),
  FINANCE_MANAGER("재정 담당", false, EnumSet.noneOf(Permission.class));

  private final String label;
  private final boolean protectedRole;
  private final EnumSet<Permission> defaultPermissions;

  BuiltInRole(String label, boolean protectedRole, EnumSet<Permission> defaultPermissions) {
    this.label = label;
    this.protectedRole = protectedRole;
    this.defaultPermissions = defaultPermissions;
  }

  public String getLabel() {
    return label;
  }

  public boolean isProtectedRole() {
    return protectedRole;
  }

  public Set<Permission> getDefaultPermissions() {
    return EnumSet.copyOf(defaultPermissions);
  }
}
