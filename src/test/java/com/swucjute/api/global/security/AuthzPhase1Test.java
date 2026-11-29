package com.swucjute.api.global.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.swucjute.api.domain.auth.service.AuthService;
import com.swucjute.api.domain.member.entity.Member;
import com.swucjute.api.domain.member.entity.MemberRole;
import com.swucjute.api.domain.member.entity.MemberStatus;
import com.swucjute.api.domain.member.repository.MemberRepository;
import com.swucjute.api.domain.platform.entity.Platform;
import com.swucjute.api.domain.platform.repository.PlatformRepository;
import com.swucjute.api.domain.role.entity.BuiltInRole;
import com.swucjute.api.domain.role.repository.RoleAssignmentRepository;
import com.swucjute.api.domain.role.repository.RoleRepository;
import com.swucjute.api.support.RoleTestSupport;
import java.time.LocalDateTime;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultMatcher;

/** 권한 1단계: 토큰이 아니라 DB의 현재 역할·상태로 인증·인가한다. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthzPhase1Test {

  @Autowired MockMvc mvc;
  @Autowired MemberRepository members;
  @Autowired PlatformRepository platforms;
  @Autowired JwtTokenProvider jwt;
  @Autowired AuthService authService;
  @Autowired RoleRepository roles;
  @Autowired RoleAssignmentRepository roleAssignments;

  private static final ResultMatcher NOT_BLOCKED_BY_AUTH =
      r -> assertThat(r.getResponse().getStatus()).isNotIn(401, 403);

  @Test
  void activeMemberCanUseProtectedApi() throws Exception {
    Member m = member(MemberRole.USER, MemberStatus.ACTIVE);
    mvc.perform(createPlatform(token(m, MemberRole.USER))).andExpect(status().isOk());
  }

  @Test
  void blockedMemberIsRejectedEvenWithValidToken() throws Exception {
    Member m = member(MemberRole.USER, MemberStatus.BLOCKED);
    String token = token(m, MemberRole.USER);

    mvc.perform(createPlatform(token))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.message").value("이용이 제한된 계정입니다"));
    mvc.perform(get("/api/v1/members/me").header("Authorization", token))
        .andExpect(status().isForbidden());
    // 공개 GET은 그대로 열려 있다
    mvc.perform(get("/api/v1/platforms").header("Authorization", token)).andExpect(status().isOk());
  }

  @Test
  void pendingMemberCanOnlyUseOnboardingApis() throws Exception {
    Member m = member(MemberRole.USER, MemberStatus.PENDING);
    String token = token(m, MemberRole.USER);

    mvc.perform(get("/api/v1/members/me").header("Authorization", token))
        .andExpect(NOT_BLOCKED_BY_AUTH);
    mvc.perform(
            get("/api/v1/members/church-lookup")
                .param("name", "없는사람")
                .param("birthDate", "2000-01-01")
                .param("phoneNumber", "010-0000-0000")
                .header("Authorization", token))
        // 인증 게이트를 통과해 서비스까지 도달: 교적이 없으므로 404
        .andExpect(status().isNotFound());
    mvc.perform(createPlatform(token))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.message").value("관리자 승인 후 이용할 수 있습니다"));
  }

  @Test
  void withdrawnMemberIsUnauthenticated() throws Exception {
    Member m = member(MemberRole.USER, MemberStatus.ACTIVE);
    String token = token(m, MemberRole.USER);
    m.withdraw(LocalDateTime.now());
    members.saveAndFlush(m);

    mvc.perform(createPlatform(token)).andExpect(status().isUnauthorized());
  }

  @Test
  void revokedAdminLosesPermissionImmediately() throws Exception {
    // 최고관리자였다가 회수된 회원: 같은 토큰으로 바로 권한을 잃는다 (토큰의 role claim은 쓰지 않는다)
    Member m = member(MemberRole.ADMIN, MemberStatus.ACTIVE);
    var assignment = RoleTestSupport.grant(roles, roleAssignments, m, BuiltInRole.SUPER_ADMIN);
    String token = token(m, MemberRole.ADMIN);
    Platform p = platform(m);
    mvc.perform(get("/api/v1/members").header("Authorization", token)).andExpect(status().isOk());

    RoleTestSupport.revoke(roleAssignments, assignment);

    mvc.perform(approve(p, token)).andExpect(status().isForbidden());
    mvc.perform(get("/api/v1/members").header("Authorization", token))
        .andExpect(status().isForbidden());
  }

  @Test
  void grantedRoleGetsPermissionWithoutReissuingToken() throws Exception {
    Member m = member(MemberRole.USER, MemberStatus.ACTIVE);
    String oldToken = token(m, MemberRole.USER);
    Platform p = platform(m);
    mvc.perform(approve(p, oldToken)).andExpect(status().isForbidden());

    // 플랫폼팀 역할을 받으면 같은 토큰으로 플랫폼 승인은 되지만, 회원 관리는 여전히 불가
    RoleTestSupport.grant(roles, roleAssignments, m, BuiltInRole.PLATFORM_TEAM);
    mvc.perform(approve(p, oldToken)).andExpect(status().isOk());
    mvc.perform(get("/api/v1/members").header("Authorization", oldToken))
        .andExpect(status().isForbidden());
  }

  @Test
  void memberRoleColumnAloneGrantsNothing() throws Exception {
    // 기존 member_role=ADMIN 값만으로는 권한이 없다 (권한은 역할 부여로만)
    Member m = member(MemberRole.ADMIN, MemberStatus.ACTIVE);
    mvc.perform(get("/api/v1/members").header("Authorization", token(m, MemberRole.ADMIN)))
        .andExpect(status().isForbidden());
  }

  @Test
  void pendingSuperAdminHasNoPermission() throws Exception {
    Member m = member(MemberRole.USER, MemberStatus.PENDING);
    RoleTestSupport.grant(roles, roleAssignments, m, BuiltInRole.SUPER_ADMIN);
    mvc.perform(get("/api/v1/members").header("Authorization", token(m, MemberRole.USER)))
        .andExpect(status().isForbidden());
  }

  @Test
  void blockedMemberCannotRefreshToken() throws Exception {
    Member m = member(MemberRole.USER, MemberStatus.ACTIVE);
    String refreshToken = authService.login(m.getId()).refreshToken();
    m.changeStatus(MemberStatus.BLOCKED);
    members.saveAndFlush(m);

    mvc.perform(
            post("/api/v1/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"refreshToken\":\"" + refreshToken + "\"}"))
        .andExpect(status().isForbidden());
  }

  private Member member(MemberRole role, MemberStatus status) {
    Member m = Member.ofKakao(UUID.randomUUID().toString(), null);
    m.changeRole(role);
    m.changeStatus(status);
    return members.saveAndFlush(m);
  }

  private String token(Member m, MemberRole claimRole) {
    return "Bearer " + jwt.createAccessToken(m.getId(), claimRole);
  }

  private Platform platform(Member owner) {
    return platforms.saveAndFlush(
        Platform.create(owner, "권한 테스트", null, null, null, null, null, null, null, null));
  }

  private static org.springframework.test.web.servlet.RequestBuilder createPlatform(String token) {
    return post("/api/v1/platforms")
        .header("Authorization", token)
        .contentType(MediaType.APPLICATION_JSON)
        .content("{\"title\":\"새 플랫폼\"}");
  }

  private static org.springframework.test.web.servlet.RequestBuilder approve(
      Platform p, String token) {
    return patch("/api/v1/platforms/{id}/approval-status", p.getId())
        .header("Authorization", token)
        .contentType(MediaType.APPLICATION_JSON)
        .content("{\"approvalStatus\":\"APPROVED\"}");
  }
}
