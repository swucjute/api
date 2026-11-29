package com.swucjute.api.domain.role.dto;

import com.swucjute.api.global.security.authz.Permission;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.Set;

public record RoleCreateRequest(
    @NotBlank
        @Pattern(
            regexp = "[A-Z][A-Z0-9_]{1,49}",
            message = "역할 코드는 대문자·숫자·밑줄(예: SURVEY_TEAM)이어야 합니다")
        String code,
    @NotBlank @Size(max = 100) String name,
    @Size(max = 500) String description,
    @NotNull Set<Permission> permissions) {}
