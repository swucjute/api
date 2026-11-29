package com.swucjute.api.domain.role.dto;

import com.swucjute.api.global.security.authz.Permission;
import jakarta.validation.constraints.NotNull;
import java.util.Set;

public record RolePermissionsUpdateRequest(@NotNull Set<Permission> permissions) {}
