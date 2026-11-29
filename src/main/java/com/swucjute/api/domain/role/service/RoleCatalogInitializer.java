package com.swucjute.api.domain.role.service;

import com.swucjute.api.domain.member.entity.MemberRole;
import com.swucjute.api.domain.member.repository.MemberRepository;
import com.swucjute.api.domain.role.entity.AuthzAuditLog;
import com.swucjute.api.domain.role.entity.BuiltInRole;
import com.swucjute.api.domain.role.entity.Role;
import com.swucjute.api.domain.role.entity.RoleAssignment;
import com.swucjute.api.domain.role.entity.RoleScope;
import com.swucjute.api.domain.role.repository.AuthzAuditLogRepository;
import com.swucjute.api.domain.role.repository.RoleAssignmentRepository;
import com.swucjute.api.domain.role.repository.RoleRepository;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 서버 시작 시 1) 기본 역할 중 DB에 없는 것만 기본 권한으로 만들고(기존 역할은 건드리지 않음), 2) 최고관리자가 한 명도 없을 때에만 기존
 * member_role=ADMIN 회원을 SUPER_ADMIN으로 지정한다(최초 관리자 부트스트랩). 최고관리자가 한 명이라도 있으면 2)는 아무것도 하지 않으므로 이 경로로
 * 권한이 늘어나지 않는다. 여러 서버가 동시에 시작해도 UNIQUE 제약으로 한 번만 반영된다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RoleCatalogInitializer {

  private final RoleRepository roles;
  private final RoleAssignmentRepository assignments;
  private final AuthzAuditLogRepository auditLogs;
  private final MemberRepository members;
  private final TransactionTemplate tx;

  @EventListener(ApplicationReadyEvent.class)
  public void initialize() {
    for (BuiltInRole builtIn : BuiltInRole.values()) {
      try {
        tx.executeWithoutResult(
            s -> {
              if (!roles.existsByCode(builtIn.name())) roles.saveAndFlush(Role.builtIn(builtIn));
            });
      } catch (DataIntegrityViolationException e) {
        // 다른 서버가 먼저 만듦
      }
    }
    try {
      tx.executeWithoutResult(s -> bootstrapSuperAdmins());
    } catch (DataIntegrityViolationException e) {
      // 다른 서버가 먼저 지정함
    }
  }

  private void bootstrapSuperAdmins() {
    LocalDateTime now = LocalDateTime.now();
    String code = BuiltInRole.SUPER_ADMIN.name();
    if (assignments.countActiveHolders(code, now) > 0) return;
    Role superAdmin = roles.findByCode(code).orElseThrow();
    var admins = members.findByMemberRoleAndDeletedAtIsNull(MemberRole.ADMIN);
    for (var admin : admins) {
      assignments.save(RoleAssignment.grant(admin, superAdmin, RoleScope.GLOBAL, null, null, null));
      auditLogs.save(
          AuthzAuditLog.of(
              null,
              AuthzAuditLog.Action.ROLE_GRANTED,
              admin.getId(),
              code,
              "bootstrap: 최고관리자가 없어 기존 ADMIN 회원을 지정"));
    }
    if (!admins.isEmpty()) log.info("최초 최고관리자 {}명 지정 (기존 ADMIN)", admins.size());
  }
}
