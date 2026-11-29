package com.swucjute.api.domain.role;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.swucjute.api.domain.member.entity.Member;
import com.swucjute.api.domain.member.entity.MemberRole;
import com.swucjute.api.domain.member.entity.MemberStatus;
import com.swucjute.api.domain.member.repository.MemberRepository;
import com.swucjute.api.domain.role.entity.BuiltInRole;
import com.swucjute.api.domain.role.entity.Role;
import com.swucjute.api.domain.role.entity.RoleAssignment;
import com.swucjute.api.domain.role.entity.RoleScope;
import com.swucjute.api.domain.role.repository.AuthzAuditLogRepository;
import com.swucjute.api.domain.role.repository.RoleAssignmentRepository;
import com.swucjute.api.domain.role.repository.RoleRepository;
import com.swucjute.api.domain.role.service.RoleCatalogInitializer;
import com.swucjute.api.global.security.JwtTokenProvider;
import com.swucjute.api.global.security.authz.Permission;
import com.swucjute.api.support.RoleTestSupport;
import java.time.LocalDateTime;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RoleAdminApiTest {

  @Autowired MockMvc mvc;
  @Autowired ObjectMapper om;
  @Autowired MemberRepository members;
  @Autowired RoleRepository roles;
  @Autowired RoleAssignmentRepository assignments;
  @Autowired AuthzAuditLogRepository auditLogs;
  @Autowired RoleCatalogInitializer initializer;
  @Autowired JwtTokenProvider jwt;

  Member superAdmin;
  String superToken;

  @BeforeEach
  void setUp() {
    superAdmin = member();
    RoleTestSupport.grant(roles, assignments, superAdmin, BuiltInRole.SUPER_ADMIN);
    superToken = token(superAdmin);
  }

  @Test
  void builtInRolesAreSeededWithDefaultPermissions() throws Exception {
    mvc.perform(get("/api/v1/admin/roles").header("Authorization", superToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data[?(@.code == 'SUPER_ADMIN')].protectedRole").value(true))
        .andExpect(
            jsonPath("$.data[?(@.code == 'PLATFORM_TEAM')].permissions[*]")
                .value(
                    org.hamcrest.Matchers.containsInAnyOrder(
                        "PLATFORM_MANAGE_ANY", "PLATFORM_REVIEW")));
    mvc.perform(get("/api/v1/admin/permissions").header("Authorization", superToken))
        .andExpect(jsonPath("$.data.length()").value(Permission.values().length));
  }

  @Test
  void grantShowsInMyInfoAndIsAudited() throws Exception {
    Member target = member();
    long assignmentId = id(grant(superToken, target, "WORSHIP_MANAGER").andExpect(status().isOk()));

    mvc.perform(get("/api/v1/members/me").header("Authorization", token(target)))
        .andExpect(jsonPath("$.data.roles[0]").value("WORSHIP_MANAGER"))
        .andExpect(jsonPath("$.data.permissions[0]").value("WORSHIP_MANAGE"));
    grant(superToken, target, "WORSHIP_MANAGER")
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.message").value("이미 부여된 역할입니다"));

    mvc.perform(
            delete("/api/v1/admin/members/{m}/roles/{a}", target.getId(), assignmentId)
                .header("Authorization", superToken))
        .andExpect(status().isOk());
    mvc.perform(get("/api/v1/members/me").header("Authorization", token(target)))
        .andExpect(jsonPath("$.data.permissions.length()").value(0));
    mvc.perform(
            get("/api/v1/admin/authz-audit-logs")
                .param("targetMemberId", target.getId().toString())
                .header("Authorization", superToken))
        .andExpect(jsonPath("$.data.content[0].action").value("ROLE_REVOKED"))
        .andExpect(jsonPath("$.data.content[1].action").value("ROLE_GRANTED"))
        .andExpect(jsonPath("$.data.content[1].actorMemberId").value(superAdmin.getId()));
  }

  @Test
  void cannotChangeOwnRoles() throws Exception {
    grant(superToken, superAdmin, "WORSHIP_MANAGER")
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.message").value("자기 자신의 역할은 바꿀 수 없습니다"));
  }

  @Test
  void roleManagerWithoutSuperAdminCannotGrantProtectedRoleOrEscalate() throws Exception {
    // ROLE_MANAGE만 가진 사용자 정의 역할의 담당자
    Role roleManager =
        roles.save(
            Role.custom(
                "ROLE_MANAGER_" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(),
                "역할 담당",
                null,
                Set.of(Permission.ROLE_MANAGE)));
    Member manager = member();
    assignments.saveAndFlush(
        RoleAssignment.grant(manager, roleManager, RoleScope.GLOBAL, null, null, null));
    String managerToken = token(manager);

    grant(managerToken, member(), "SUPER_ADMIN")
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.message").value("보호 역할은 최고관리자만 부여·회수할 수 있습니다"));
    grant(managerToken, member(), "WORSHIP_MANAGER").andExpect(status().isOk());

    mvc.perform(
            post("/api/v1/admin/roles")
                .header("Authorization", managerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"code\":\"SNEAKY\",\"name\":\"우회\",\"permissions\":[\"MEMBER_MANAGE\"]}"))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.message").value("자신에게 없는 권한은 역할에 넣을 수 없습니다"));
  }

  @Test
  void protectedRolePermissionsAreImmutableAndBuiltInRolesCannotBeDeleted() throws Exception {
    Role superRole = roles.findByCode("SUPER_ADMIN").orElseThrow();
    mvc.perform(
            put("/api/v1/admin/roles/{id}/permissions", superRole.getId())
                .header("Authorization", superToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"permissions\":[]}"))
        .andExpect(status().isForbidden());
    Role leader = roles.findByCode("LEADER").orElseThrow();
    mvc.perform(
            delete("/api/v1/admin/roles/{id}", leader.getId()).header("Authorization", superToken))
        .andExpect(status().isForbidden());
  }

  @Test
  void customRoleLifecycle() throws Exception {
    long usedRoleId = createRole("SURVEY");
    long unusedRoleId = createRole("TEMP");
    String usedCode = roles.findById(usedRoleId).orElseThrow().getCode();
    Member target = member();
    long assignmentId = id(grant(superToken, target, usedCode).andExpect(status().isOk()));
    mvc.perform(
            delete("/api/v1/admin/members/{m}/roles/{a}", target.getId(), assignmentId)
                .header("Authorization", superToken))
        .andExpect(status().isOk());

    // 부여 이력이 있는 역할은 회수 후에도 삭제 불가(감사 이력 보존), 한 번도 안 쓴 역할은 삭제 가능
    mvc.perform(delete("/api/v1/admin/roles/{id}", usedRoleId).header("Authorization", superToken))
        .andExpect(status().isConflict());
    mvc.perform(
            delete("/api/v1/admin/roles/{id}", unusedRoleId).header("Authorization", superToken))
        .andExpect(status().isOk());
  }

  private long createRole(String prefix) throws Exception {
    String code = prefix + "_" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    return om.readTree(
            mvc.perform(
                    post("/api/v1/admin/roles")
                        .header("Authorization", superToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                            "{\"code\":\"%s\",\"name\":\"%s\",\"permissions\":[\"MEMBER_MANAGE\"]}"
                                .formatted(code, prefix)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString())
        .path("data")
        .path("roleId")
        .asLong();
  }

  @Test
  void superAdminCanBeRevokedWhileAnotherRemains() throws Exception {
    revokeOtherSuperAdmins(superAdmin);
    Member second = member();
    long secondAssignment = id(grant(superToken, second, "SUPER_ADMIN").andExpect(status().isOk()));

    mvc.perform(
            delete("/api/v1/admin/members/{m}/roles/{a}", second.getId(), secondAssignment)
                .header("Authorization", superToken))
        .andExpect(status().isOk());
  }

  @Test
  void lastSuperAdminCannotBeBlockedOrWithdrawn() throws Exception {
    revokeOtherSuperAdmins(superAdmin);
    // 회원 관리 권한은 있지만 최고관리자는 아닌 담당자
    Role memberManager =
        roles.save(
            Role.custom(
                "MEMBER_TEAM_" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(),
                "회원팀",
                null,
                Set.of(Permission.MEMBER_MANAGE)));
    Member staff = member();
    assignments.saveAndFlush(
        RoleAssignment.grant(staff, memberManager, RoleScope.GLOBAL, null, null, null));

    mvc.perform(
            patch("/api/v1/members/{id}/status", superAdmin.getId())
                .header("Authorization", token(staff))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"BLOCKED\"}"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.message").value("마지막 최고관리자는 회수하거나 비활성화할 수 없습니다"));
    mvc.perform(delete("/api/v1/members/me").header("Authorization", superToken))
        .andExpect(status().isConflict());

    // 다른 회원은 정상적으로 차단할 수 있다
    mvc.perform(
            patch("/api/v1/members/{id}/status", member().getId())
                .header("Authorization", token(staff))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"BLOCKED\"}"))
        .andExpect(status().isOk());
  }

  @Test
  void bootstrapPromotesLegacyAdminsOnlyWhenNoSuperAdminExists() {
    revokeAllSuperAdmins();
    Member legacyAdmin = member();
    legacyAdmin.changeRole(MemberRole.ADMIN);
    members.saveAndFlush(legacyAdmin);

    initializer.initialize();
    assertThat(assignments.hasActiveRole(legacyAdmin.getId(), "SUPER_ADMIN", LocalDateTime.now()))
        .isTrue();

    // 최고관리자가 이미 있으면 새 ADMIN 값은 무시된다 (이 경로로 권한이 늘지 않음)
    Member laterAdmin = member();
    laterAdmin.changeRole(MemberRole.ADMIN);
    members.saveAndFlush(laterAdmin);
    initializer.initialize();
    assertThat(assignments.hasActiveRole(laterAdmin.getId(), "SUPER_ADMIN", LocalDateTime.now()))
        .isFalse();
  }

  private void revokeOtherSuperAdmins(Member keep) {
    assignments.findActiveByRoleCode("SUPER_ADMIN", LocalDateTime.now()).stream()
        .filter(a -> !a.getMember().getId().equals(keep.getId()))
        .forEach(a -> RoleTestSupport.revoke(assignments, a));
  }

  private void revokeAllSuperAdmins() {
    assignments
        .findActiveByRoleCode("SUPER_ADMIN", LocalDateTime.now())
        .forEach(a -> RoleTestSupport.revoke(assignments, a));
  }

  private ResultActions grant(String token, Member target, String roleCode) throws Exception {
    return mvc.perform(
        post("/api/v1/admin/members/{id}/roles", target.getId())
            .header("Authorization", token)
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"roleCode\":\"" + roleCode + "\"}"));
  }

  private long id(ResultActions result) throws Exception {
    return om.readTree(result.andReturn().getResponse().getContentAsString())
        .path("data")
        .path("assignmentId")
        .asLong();
  }

  private Member member() {
    Member m = Member.ofKakao(UUID.randomUUID().toString(), null);
    m.changeStatus(MemberStatus.ACTIVE);
    return members.saveAndFlush(m);
  }

  private String token(Member m) {
    return "Bearer " + jwt.createAccessToken(m.getId(), MemberRole.USER);
  }
}
