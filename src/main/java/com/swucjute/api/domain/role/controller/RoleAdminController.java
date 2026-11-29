package com.swucjute.api.domain.role.controller;

import com.swucjute.api.domain.role.dto.AuthzAuditLogResponse;
import com.swucjute.api.domain.role.dto.PermissionResponse;
import com.swucjute.api.domain.role.dto.RoleAssignmentResponse;
import com.swucjute.api.domain.role.dto.RoleCreateRequest;
import com.swucjute.api.domain.role.dto.RoleGrantRequest;
import com.swucjute.api.domain.role.dto.RolePermissionsUpdateRequest;
import com.swucjute.api.domain.role.dto.RoleResponse;
import com.swucjute.api.domain.role.service.RoleService;
import com.swucjute.api.global.common.ApiPaths;
import com.swucjute.api.global.common.ApiResponse;
import com.swucjute.api.global.common.PageResponse;
import com.swucjute.api.global.security.MemberPrincipal;
import com.swucjute.api.global.security.authz.Permission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.Arrays;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 역할·권한 관리 (ROLE_MANAGE, 기본은 최고관리자). */
@Tag(name = "Role Admin", description = "역할·권한 관리 API")
@RestController
@RequiredArgsConstructor
@RequestMapping(ApiPaths.ADMIN)
@PreAuthorize("@authz.can('ROLE_MANAGE')")
public class RoleAdminController {

  private final RoleService roleService;

  @Operation(summary = "권한 코드 목록 (역할 편집 화면용)")
  @GetMapping("/permissions")
  public ApiResponse<List<PermissionResponse>> listPermissions() {
    return ApiResponse.success(
        Arrays.stream(Permission.values()).map(PermissionResponse::of).toList());
  }

  @Operation(summary = "역할 목록 (권한·보유 인원 포함)")
  @GetMapping("/roles")
  public ApiResponse<List<RoleResponse>> listRoles() {
    return ApiResponse.success(roleService.listRoles());
  }

  @Operation(summary = "역할 생성", description = "자신에게 없는 권한은 넣을 수 없다.")
  @PostMapping("/roles")
  public ApiResponse<RoleResponse> createRole(
      @AuthenticationPrincipal MemberPrincipal principal,
      @Valid @RequestBody RoleCreateRequest request) {
    return ApiResponse.success(roleService.createRole(principal.memberId(), request));
  }

  @Operation(summary = "역할 권한 변경", description = "보호 역할(SUPER_ADMIN·DEVELOPER)은 변경할 수 없다.")
  @PutMapping("/roles/{roleId}/permissions")
  public ApiResponse<RoleResponse> updateRolePermissions(
      @AuthenticationPrincipal MemberPrincipal principal,
      @PathVariable Long roleId,
      @Valid @RequestBody RolePermissionsUpdateRequest request) {
    return ApiResponse.success(
        roleService.updatePermissions(principal.memberId(), roleId, request.permissions()));
  }

  @Operation(summary = "역할 삭제", description = "직접 만든 역할 중 한 번도 부여된 적 없는 것만 삭제할 수 있다(이력 보존).")
  @DeleteMapping("/roles/{roleId}")
  public ApiResponse<Void> deleteRole(
      @AuthenticationPrincipal MemberPrincipal principal, @PathVariable Long roleId) {
    return ApiResponse.success(roleService.deleteRole(principal.memberId(), roleId));
  }

  @Operation(summary = "회원의 유효한 역할 목록")
  @GetMapping("/members/{memberId}/roles")
  public ApiResponse<List<RoleAssignmentResponse>> getMemberRoles(@PathVariable Long memberId) {
    return ApiResponse.success(roleService.getMemberRoles(memberId));
  }

  @Operation(
      summary = "회원에게 역할 부여",
      description = "보호 역할은 최고관리자만 부여. 자기 자신에게는 부여할 수 없다. CELL 범위면 scopeId(셀 ID) 필수.")
  @PostMapping("/members/{memberId}/roles")
  public ApiResponse<RoleAssignmentResponse> grantRole(
      @AuthenticationPrincipal MemberPrincipal principal,
      @PathVariable Long memberId,
      @Valid @RequestBody RoleGrantRequest request) {
    return ApiResponse.success(roleService.grant(principal.memberId(), memberId, request));
  }

  @Operation(summary = "회원 역할 회수", description = "마지막 최고관리자는 회수할 수 없다.")
  @DeleteMapping("/members/{memberId}/roles/{assignmentId}")
  public ApiResponse<Void> revokeRole(
      @AuthenticationPrincipal MemberPrincipal principal,
      @PathVariable Long memberId,
      @PathVariable Long assignmentId) {
    return ApiResponse.success(roleService.revoke(principal.memberId(), memberId, assignmentId));
  }

  @Operation(summary = "권한 변경 이력 (최신순)")
  @GetMapping("/authz-audit-logs")
  public ApiResponse<PageResponse<AuthzAuditLogResponse>> auditLogs(
      @RequestParam(required = false) Long targetMemberId,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size) {
    return ApiResponse.success(roleService.auditLogs(targetMemberId, page, size));
  }
}
