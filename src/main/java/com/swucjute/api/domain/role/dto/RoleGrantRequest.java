package com.swucjute.api.domain.role.dto;

import com.swucjute.api.domain.role.entity.RoleScope;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import java.time.LocalDateTime;

/** 역할 부여. scopeType 기본 GLOBAL, CELL이면 scopeId(셀 ID) 필수. expiresAt 생략 시 무기한. */
public record RoleGrantRequest(
    @NotBlank String roleCode,
    RoleScope scopeType,
    Long scopeId,
    @Future LocalDateTime expiresAt) {}
