package com.swucjute.api.support;

import com.swucjute.api.domain.member.entity.Member;
import com.swucjute.api.domain.role.entity.BuiltInRole;
import com.swucjute.api.domain.role.entity.RoleAssignment;
import com.swucjute.api.domain.role.entity.RoleScope;
import com.swucjute.api.domain.role.repository.RoleAssignmentRepository;
import com.swucjute.api.domain.role.repository.RoleRepository;
import java.time.LocalDateTime;

/** 테스트용: 회원에게 기본 역할을 부여·회수한다. 권한은 member_role이 아니라 역할 부여(member_roles)로만 생긴다. */
public final class RoleTestSupport {

  private RoleTestSupport() {}

  public static RoleAssignment grant(
      RoleRepository roles, RoleAssignmentRepository assignments, Member member, BuiltInRole role) {
    return assignments.saveAndFlush(
        RoleAssignment.grant(
            member,
            roles.findByCode(role.name()).orElseThrow(),
            RoleScope.GLOBAL,
            null,
            null,
            null));
  }

  public static void revoke(RoleAssignmentRepository assignments, RoleAssignment assignment) {
    assignment.revoke(null, LocalDateTime.now());
    assignments.saveAndFlush(assignment);
  }
}
