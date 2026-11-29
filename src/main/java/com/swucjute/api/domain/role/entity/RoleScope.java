package com.swucjute.api.domain.role.entity;

/** 역할이 적용되는 범위. CELL이면 scopeId가 셀 ID다(예: 셀 리더는 담당 셀에서만). */
public enum RoleScope {
  GLOBAL,
  CELL
}
