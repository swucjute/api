package com.swucjute.api.domain.platform;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.swucjute.api.domain.member.entity.Member;
import com.swucjute.api.domain.member.entity.MemberRole;
import com.swucjute.api.domain.member.entity.MemberStatus;
import com.swucjute.api.domain.member.repository.MemberRepository;
import com.swucjute.api.domain.platform.entity.Platform;
import com.swucjute.api.domain.platform.entity.PlatformApprovalStatus;
import com.swucjute.api.domain.platform.repository.PlatformRepository;
import com.swucjute.api.domain.role.entity.BuiltInRole;
import com.swucjute.api.domain.role.repository.RoleAssignmentRepository;
import com.swucjute.api.domain.role.repository.RoleRepository;
import com.swucjute.api.global.security.JwtTokenProvider;
import com.swucjute.api.support.RoleTestSupport;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.RequestBuilder;

/** 공개 범위: 승인 플랫폼은 누구나, 대기·반려는 제안자와 승인 권한자만. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PlatformVisibilityTest {

  @Autowired MockMvc mvc;
  @Autowired MemberRepository members;
  @Autowired PlatformRepository platforms;
  @Autowired JwtTokenProvider jwt;
  @Autowired RoleRepository roles;
  @Autowired RoleAssignmentRepository roleAssignments;

  Member owner;
  Platform pending;
  Platform rejected;
  Platform approved;

  @BeforeEach
  void setUp() {
    owner = member(MemberRole.USER);
    pending = platform("대기 " + UUID.randomUUID(), PlatformApprovalStatus.PENDING);
    rejected = platform("반려 " + UUID.randomUUID(), PlatformApprovalStatus.REJECTED);
    approved = platform("승인 " + UUID.randomUUID(), PlatformApprovalStatus.APPROVED);
  }

  @Test
  void anonymousAndOtherMembersSeeOnlyApproved() throws Exception {
    for (String token : new String[] {null, token(member(MemberRole.USER))}) {
      mvc.perform(list(pending, token)).andExpect(jsonPath("$.data.totalElements").value(0));
      mvc.perform(list(rejected, token)).andExpect(jsonPath("$.data.totalElements").value(0));
      mvc.perform(list(approved, token)).andExpect(jsonPath("$.data.totalElements").value(1));
      mvc.perform(detail(pending, token)).andExpect(status().isNotFound());
      mvc.perform(detail(approved, token)).andExpect(status().isOk());
    }
  }

  @Test
  void proposerSeesOwnPendingAndRejected() throws Exception {
    String token = token(owner);
    mvc.perform(list(pending, token)).andExpect(jsonPath("$.data.totalElements").value(1));
    mvc.perform(list(rejected, token)).andExpect(jsonPath("$.data.totalElements").value(1));
    mvc.perform(detail(rejected, token)).andExpect(status().isOk());
  }

  @Test
  void reviewerSeesAllForApproval() throws Exception {
    Member reviewer = member(MemberRole.USER);
    RoleTestSupport.grant(roles, roleAssignments, reviewer, BuiltInRole.PLATFORM_TEAM);
    String token = token(reviewer);
    mvc.perform(list(pending, token)).andExpect(jsonPath("$.data.totalElements").value(1));
    mvc.perform(detail(pending, token)).andExpect(status().isOk());
  }

  private RequestBuilder list(Platform p, String token) {
    var req = get("/api/v1/platforms").param("keyword", p.getTitle());
    return token == null ? req : req.header("Authorization", token);
  }

  private RequestBuilder detail(Platform p, String token) {
    var req = get("/api/v1/platforms/{id}", p.getId());
    return token == null ? req : req.header("Authorization", token);
  }

  private Member member(MemberRole role) {
    Member m = Member.ofKakao(UUID.randomUUID().toString(), null);
    m.changeRole(role);
    m.changeStatus(MemberStatus.ACTIVE);
    return members.saveAndFlush(m);
  }

  private String token(Member m) {
    return "Bearer " + jwt.createAccessToken(m.getId(), m.getMemberRole());
  }

  private Platform platform(String title, PlatformApprovalStatus status) {
    Platform p = Platform.create(owner, title, null, null, null, null, null, null, null, null);
    if (status != PlatformApprovalStatus.PENDING) p.changeApprovalStatus(status);
    return platforms.saveAndFlush(p);
  }
}
