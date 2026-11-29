package com.swucjute.api.domain.role.service;

import com.swucjute.api.domain.member.entity.Member;
import com.swucjute.api.domain.member.repository.CellRepository;
import com.swucjute.api.domain.member.repository.MemberRepository;
import com.swucjute.api.domain.role.dto.AuthzAuditLogResponse;
import com.swucjute.api.domain.role.dto.RoleAssignmentResponse;
import com.swucjute.api.domain.role.dto.RoleCreateRequest;
import com.swucjute.api.domain.role.dto.RoleGrantRequest;
import com.swucjute.api.domain.role.dto.RoleResponse;
import com.swucjute.api.domain.role.entity.AuthzAuditLog;
import com.swucjute.api.domain.role.entity.AuthzAuditLog.Action;
import com.swucjute.api.domain.role.entity.BuiltInRole;
import com.swucjute.api.domain.role.entity.Role;
import com.swucjute.api.domain.role.entity.RoleAssignment;
import com.swucjute.api.domain.role.entity.RoleScope;
import com.swucjute.api.domain.role.repository.AuthzAuditLogRepository;
import com.swucjute.api.domain.role.repository.RoleAssignmentRepository;
import com.swucjute.api.domain.role.repository.RoleRepository;
import com.swucjute.api.global.common.PageResponse;
import com.swucjute.api.global.exception.CustomException;
import com.swucjute.api.global.exception.ErrorCode;
import com.swucjute.api.global.security.authz.Permission;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 역할·권한 관리 (ROLE_MANAGE). 안전 규칙:
 *
 * <ul>
 *   <li>보호 역할(SUPER_ADMIN·DEVELOPER): 권한 변경·삭제 불가, 부여·회수는 최고관리자만 (D01·D02)
 *   <li>자기 자신의 역할은 부여·회수할 수 없다
 *   <li>자신에게 없는 권한은 역할에 넣을 수 없다 (권한 상승 방지)
 *   <li>마지막 최고관리자는 회수할 수 없다
 *   <li>모든 변경은 authz_audit_logs에 남긴다
 * </ul>
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RoleService {

  private static final String SUPER_ADMIN = BuiltInRole.SUPER_ADMIN.name();

  private final RoleRepository roles;
  private final RoleAssignmentRepository assignments;
  private final AuthzAuditLogRepository auditLogs;
  private final MemberRepository members;
  private final CellRepository cells;

  public List<RoleResponse> listRoles() {
    LocalDateTime now = LocalDateTime.now();
    return roles.findAllByOrderByIdAsc().stream()
        .map(r -> RoleResponse.of(r, assignments.countActiveByRole(r.getId(), now)))
        .toList();
  }

  @Transactional
  public RoleResponse createRole(Long actorId, RoleCreateRequest req) {
    requireOwnedPermissions(actorId, req.permissions());
    if (roles.existsByCode(req.code())) {
      throw new CustomException(ErrorCode.ROLE_CODE_DUPLICATED);
    }
    Role role =
        roles.save(
            Role.custom(req.code(), req.name().trim(), req.description(), req.permissions()));
    audit(
        actorId,
        Action.ROLE_CREATED,
        null,
        role.getCode(),
        "permissions=" + sorted(req.permissions()));
    return RoleResponse.of(role, 0);
  }

  @Transactional
  public RoleResponse updatePermissions(Long actorId, Long roleId, Set<Permission> permissions) {
    Role role = findRole(roleId);
    if (role.isProtectedRole()) {
      throw new CustomException(ErrorCode.ROLE_PROTECTED);
    }
    requireOwnedPermissions(actorId, permissions);
    String before = sorted(role.permissionSet());
    role.changePermissions(permissions);
    audit(
        actorId,
        Action.ROLE_PERMISSIONS_CHANGED,
        null,
        role.getCode(),
        before + " -> " + sorted(permissions));
    return RoleResponse.of(role, assignments.countActiveByRole(roleId, LocalDateTime.now()));
  }

  @Transactional
  public Void deleteRole(Long actorId, Long roleId) {
    Role role = findRole(roleId);
    if (role.isBuiltIn() || role.isProtectedRole()) {
      throw new CustomException(ErrorCode.ROLE_PROTECTED);
    }
    // 회수된 부여도 감사 이력으로 남기므로, 한 번이라도 부여된 역할은 삭제하지 않는다(권한을 비워 두면 된다).
    if (assignments.existsByRoleId(roleId)) {
      throw new CustomException(ErrorCode.ROLE_IN_USE);
    }
    audit(actorId, Action.ROLE_DELETED, null, role.getCode(), null);
    roles.delete(role);
    return null;
  }

  public List<RoleAssignmentResponse> getMemberRoles(Long memberId) {
    findMember(memberId);
    return assignments.findActiveByMember(memberId, LocalDateTime.now()).stream()
        .map(RoleAssignmentResponse::of)
        .toList();
  }

  @Transactional
  public RoleAssignmentResponse grant(Long actorId, Long memberId, RoleGrantRequest req) {
    if (actorId.equals(memberId)) {
      throw new CustomException(ErrorCode.ROLE_SELF_GRANT_DENIED);
    }
    Role role =
        roles
            .findByCode(req.roleCode())
            .orElseThrow(() -> new CustomException(ErrorCode.ROLE_NOT_FOUND));
    requireCanHandle(actorId, role);
    Member target = findMember(memberId);
    RoleScope scope = req.scopeType() == null ? RoleScope.GLOBAL : req.scopeType();
    if (scope == RoleScope.CELL) {
      if (req.scopeId() == null) throw new CustomException(ErrorCode.INVALID_INPUT);
      cells
          .findById(req.scopeId())
          .orElseThrow(() -> new CustomException(ErrorCode.CELL_NOT_FOUND));
    }
    try {
      RoleAssignment saved =
          assignments.saveAndFlush(
              RoleAssignment.grant(
                  target, role, scope, req.scopeId(), findMember(actorId), req.expiresAt()));
      audit(actorId, Action.ROLE_GRANTED, memberId, role.getCode(), scopeDetail(saved));
      return RoleAssignmentResponse.of(saved);
    } catch (DataIntegrityViolationException e) {
      // 같은 회원·역할·범위의 유효한 부여가 이미 있음 (active_key UNIQUE)
      throw new CustomException(ErrorCode.ROLE_ALREADY_GRANTED);
    }
  }

  @Transactional
  public Void revoke(Long actorId, Long memberId, Long assignmentId) {
    if (actorId.equals(memberId)) {
      throw new CustomException(ErrorCode.ROLE_SELF_GRANT_DENIED);
    }
    LocalDateTime now = LocalDateTime.now();
    RoleAssignment a =
        assignments
            .lockById(assignmentId)
            .filter(x -> x.getMember().getId().equals(memberId) && x.isActive(now))
            .orElseThrow(() -> new CustomException(ErrorCode.ROLE_ASSIGNMENT_NOT_FOUND));
    requireCanHandle(actorId, a.getRole());
    if (SUPER_ADMIN.equals(a.getRole().getCode())
        && assignments.countActiveHolders(SUPER_ADMIN, now) <= 1) {
      throw new CustomException(ErrorCode.LAST_SUPER_ADMIN);
    }
    a.revoke(findMember(actorId), now);
    audit(actorId, Action.ROLE_REVOKED, memberId, a.getRole().getCode(), scopeDetail(a));
    return null;
  }

  public PageResponse<AuthzAuditLogResponse> auditLogs(Long targetMemberId, int page, int size) {
    var pageable = PageRequest.of(page, size);
    var result =
        targetMemberId == null
            ? auditLogs.findAllByOrderByIdDesc(pageable)
            : auditLogs.findByTargetMemberIdOrderByIdDesc(targetMemberId, pageable);
    return PageResponse.of(result.map(AuthzAuditLogResponse::of));
  }

  /** 회원 차단·비활성화 전에 호출: 마지막 최고관리자를 잃지 않게 한다. */
  public void requireNotLastSuperAdmin(Long memberId) {
    LocalDateTime now = LocalDateTime.now();
    if (assignments.hasActiveRole(memberId, SUPER_ADMIN, now)
        && assignments.countActiveHolders(SUPER_ADMIN, now) <= 1) {
      throw new CustomException(ErrorCode.LAST_SUPER_ADMIN);
    }
  }

  private void requireCanHandle(Long actorId, Role role) {
    if (role.isProtectedRole()
        && !assignments.hasActiveRole(actorId, SUPER_ADMIN, LocalDateTime.now())) {
      throw new CustomException(ErrorCode.ROLE_PROTECTED_GRANT_DENIED);
    }
  }

  private void requireOwnedPermissions(Long actorId, Set<Permission> requested) {
    Set<Permission> owned = assignments.findActiveGlobalPermissions(actorId, LocalDateTime.now());
    if (!owned.containsAll(requested)) {
      throw new CustomException(ErrorCode.ROLE_PERMISSION_ESCALATION);
    }
  }

  private Role findRole(Long roleId) {
    return roles.findById(roleId).orElseThrow(() -> new CustomException(ErrorCode.ROLE_NOT_FOUND));
  }

  private Member findMember(Long memberId) {
    return members
        .findById(memberId)
        .filter(m -> !m.isWithdrawn())
        .orElseThrow(() -> new CustomException(ErrorCode.MEMBER_NOT_FOUND));
  }

  private void audit(Long actorId, Action action, Long targetId, String roleCode, String detail) {
    auditLogs.save(AuthzAuditLog.of(actorId, action, targetId, roleCode, detail));
  }

  private static String sorted(Set<Permission> permissions) {
    return new TreeSet<>(permissions).toString();
  }

  private static String scopeDetail(RoleAssignment a) {
    return "scope="
        + a.getScopeType()
        + (a.getScopeId() == null ? "" : ":" + a.getScopeId())
        + (a.getExpiresAt() == null ? "" : ", expiresAt=" + a.getExpiresAt());
  }
}
