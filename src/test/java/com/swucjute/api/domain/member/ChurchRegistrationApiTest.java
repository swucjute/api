package com.swucjute.api.domain.member;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.swucjute.api.domain.member.entity.ChurchMember;
import com.swucjute.api.domain.member.entity.Gender;
import com.swucjute.api.domain.member.entity.Member;
import com.swucjute.api.domain.member.entity.MemberRole;
import com.swucjute.api.domain.member.entity.MemberStatus;
import com.swucjute.api.domain.member.repository.ChurchMemberRepository;
import com.swucjute.api.domain.member.repository.MemberProfileRepository;
import com.swucjute.api.domain.member.repository.MemberRepository;
import com.swucjute.api.domain.role.entity.BuiltInRole;
import com.swucjute.api.domain.role.repository.RoleAssignmentRepository;
import com.swucjute.api.domain.role.repository.RoleRepository;
import com.swucjute.api.global.security.JwtTokenProvider;
import com.swucjute.api.support.RoleTestSupport;
import java.time.LocalDate;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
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
class ChurchRegistrationApiTest {

  private static final AtomicInteger SEQ = new AtomicInteger(1000);

  @Autowired MockMvc mvc;
  @Autowired ObjectMapper om;
  @Autowired MemberRepository members;
  @Autowired MemberProfileRepository profiles;
  @Autowired ChurchMemberRepository churchMembers;
  @Autowired JwtTokenProvider jwt;
  @Autowired RoleRepository roles;
  @Autowired RoleAssignmentRepository roleAssignments;

  String adminToken;

  @BeforeEach
  void setUp() {
    Member admin = member(MemberRole.USER, MemberStatus.ACTIVE);
    RoleTestSupport.grant(roles, roleAssignments, admin, BuiltInRole.SUPER_ADMIN);
    adminToken = token(admin);
  }

  @Test
  void unmatchedYouthRequestsApprovalThenRegistersProfileAndBecomesActive() throws Exception {
    Member m = member(MemberRole.USER, MemberStatus.PENDING);
    String token = token(m);
    String name = uniqueName();
    String phone = uniquePhone();

    // 교적이 없어 프로필 등록이 막힌다
    registerProfile(token, name, phone).andExpect(status().isNotFound());

    long requestId =
        id(
            requestRegistration(token, name, phone)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING")));
    requestRegistration(token, name, phone)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.message").value("처리 대기 중인 교적 등록 요청이 있습니다"));

    mvc.perform(
            get("/api/v1/admin/church-registration-requests").header("Authorization", adminToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.content[?(@.requestId == " + requestId + ")]").exists());

    mvc.perform(
            post("/api/v1/admin/church-registration-requests/{id}/approve", requestId)
                .header("Authorization", adminToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.status").value("APPROVED"))
        .andExpect(jsonPath("$.data.churchMemberId").isNumber());

    mvc.perform(
            get("/api/v1/members/me/church-registration-requests/latest")
                .header("Authorization", token))
        .andExpect(jsonPath("$.data.status").value("APPROVED"));

    // 승인 후 프로필 등록 → 승인된 교적에 연결되고 ACTIVE
    registerProfile(token, name, phone).andExpect(status().isOk());
    assertThat(members.findById(m.getId()).orElseThrow().getStatus())
        .isEqualTo(MemberStatus.ACTIVE);
    assertThat(profiles.findByMemberId(m.getId()).orElseThrow().getChurchMember()).isNotNull();
  }

  @Test
  void approveCanLinkExistingChurchMemberInsteadOfCreatingDuplicate() throws Exception {
    // 교적에는 다른 표기/번호로 올라가 있어 자동 매칭되지 않는 경우
    ChurchMember existing =
        churchMembers.save(
            ChurchMember.create(
                "기존교적" + SEQ.incrementAndGet(),
                Gender.FEMALE,
                LocalDate.of(1990, 1, 1),
                uniquePhone(),
                null));
    Member m = member(MemberRole.USER, MemberStatus.PENDING);
    String token = token(m);
    String name = uniqueName();
    String phone = uniquePhone();
    long requestId = id(requestRegistration(token, name, phone).andExpect(status().isOk()));

    mvc.perform(
            post("/api/v1/admin/church-registration-requests/{id}/approve", requestId)
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"linkChurchMemberId\":" + existing.getId() + "}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.churchMemberId").value(existing.getId()));

    registerProfile(token, name, phone).andExpect(status().isOk());
    assertThat(profiles.findByMemberId(m.getId()).orElseThrow().getChurchMember().getId())
        .isEqualTo(existing.getId());
  }

  @Test
  void requestIsRejectedWhenChurchRecordAlreadyExists() throws Exception {
    String name = uniqueName();
    String phone = uniquePhone();
    churchMembers.save(
        ChurchMember.create(name, Gender.FEMALE, LocalDate.of(2001, 2, 3), phone, null));

    requestRegistration(token(member(MemberRole.USER, MemberStatus.PENDING)), name, phone)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.message").value("이미 교적에 등록되어 있습니다. 프로필 등록을 진행해주세요"));
  }

  @Test
  void lookupReturnsOnlyMatchedWithoutPersonalInfoAndProfileUsesChurchGender() throws Exception {
    String name = uniqueName();
    String phone = uniquePhone();
    churchMembers.save(
        ChurchMember.create(name, Gender.MALE, LocalDate.of(2001, 2, 3), phone, null));
    Member m = member(MemberRole.USER, MemberStatus.PENDING);

    mvc.perform(lookup(token(m), name, "2001-02-03", phone))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.matched").value(true))
        .andExpect(jsonPath("$.data.phoneNumber").doesNotExist())
        .andExpect(jsonPath("$.data.birthDate").doesNotExist())
        .andExpect(jsonPath("$.data.gender").doesNotExist());

    // 성별을 보내지 않으면 교적의 성별로 등록된다
    mvc.perform(
            post("/api/v1/members/me/profile")
                .header("Authorization", token(m))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"name\":\"%s\",\"birthDate\":\"2001-02-03\",\"phoneNumber\":\"%s\",\"department\":\"YOUTH\"}"
                        .formatted(name, phone)))
        .andExpect(status().isOk());
    assertThat(profiles.findByMemberId(m.getId()).orElseThrow().getGender()).isEqualTo(Gender.MALE);
  }

  @Test
  void partialMatchCannotImpersonateAndGoesToRegistrationRequest() throws Exception {
    // 타인의 이름·생년월일은 알지만 전화번호는 모르는 경우 (또는 본인 번호가 바뀐 경우)
    String name = uniqueName();
    churchMembers.save(
        ChurchMember.create(name, Gender.FEMALE, LocalDate.of(2001, 2, 3), uniquePhone(), null));
    Member m = member(MemberRole.USER, MemberStatus.PENDING);
    String token = token(m);
    String otherPhone = uniquePhone();

    mvc.perform(lookup(token, name, "2001-02-03", otherPhone)).andExpect(status().isNotFound());
    registerProfile(token, name, otherPhone).andExpect(status().isNotFound());
    assertThat(members.findById(m.getId()).orElseThrow().getStatus())
        .isEqualTo(MemberStatus.PENDING);

    // 등록 요청은 받아주고, 담당자에게 유사 후보로 보인다
    long requestId = id(requestRegistration(token, name, otherPhone).andExpect(status().isOk()));
    mvc.perform(
            get("/api/v1/admin/church-registration-requests").header("Authorization", adminToken))
        .andExpect(
            jsonPath("$.data.content[?(@.requestId == " + requestId + ")].candidates.length()")
                .value(1));
  }

  @Test
  void rejectedMemberCanRequestAgainAndCancelOwnRequest() throws Exception {
    Member m = member(MemberRole.USER, MemberStatus.PENDING);
    String token = token(m);
    String name = uniqueName();
    String phone = uniquePhone();
    long first = id(requestRegistration(token, name, phone));

    mvc.perform(
            post("/api/v1/admin/church-registration-requests/{id}/reject", first)
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"reason\":\"교적 확인 불가\"}"))
        .andExpect(jsonPath("$.data.status").value("REJECTED"))
        .andExpect(jsonPath("$.data.rejectReason").value("교적 확인 불가"));
    // 처리된 요청은 다시 처리할 수 없다
    mvc.perform(
            post("/api/v1/admin/church-registration-requests/{id}/approve", first)
                .header("Authorization", adminToken))
        .andExpect(status().isConflict());

    long second = id(requestRegistration(token, name, phone).andExpect(status().isOk()));
    // 다른 회원은 내 요청을 취소할 수 없다
    mvc.perform(
            delete("/api/v1/members/me/church-registration-requests/{id}", second)
                .header("Authorization", token(member(MemberRole.USER, MemberStatus.PENDING))))
        .andExpect(status().isNotFound());
    mvc.perform(
            delete("/api/v1/members/me/church-registration-requests/{id}", second)
                .header("Authorization", token))
        .andExpect(status().isOk());
    mvc.perform(
            get("/api/v1/members/me/church-registration-requests/latest")
                .header("Authorization", token))
        .andExpect(jsonPath("$.data.status").value("CANCELLED"));
  }

  @Test
  void onlyReviewerCanManageRequests() throws Exception {
    String userToken = token(member(MemberRole.USER, MemberStatus.ACTIVE));
    mvc.perform(
            get("/api/v1/admin/church-registration-requests").header("Authorization", userToken))
        .andExpect(status().isForbidden());
    mvc.perform(
            post("/api/v1/admin/church-registration-requests/1/approve")
                .header("Authorization", userToken))
        .andExpect(status().isForbidden());
  }

  @Test
  void churchLookupWithoutRequiredParameterReturns400() throws Exception {
    mvc.perform(
            get("/api/v1/members/church-lookup")
                .param("name", "누구")
                .param("birthDate", "2000-01-01")
                .header("Authorization", token(member(MemberRole.USER, MemberStatus.PENDING))))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value("phoneNumber 파라미터가 필요합니다"));
  }

  private org.springframework.test.web.servlet.RequestBuilder lookup(
      String token, String name, String birthDate, String phone) {
    return get("/api/v1/members/church-lookup")
        .param("name", name)
        .param("birthDate", birthDate)
        .param("phoneNumber", phone)
        .header("Authorization", token);
  }

  private ResultActions requestRegistration(String token, String name, String phone)
      throws Exception {
    return mvc.perform(
        post("/api/v1/members/me/church-registration-requests")
            .header("Authorization", token)
            .contentType(MediaType.APPLICATION_JSON)
            .content(
                "{\"name\":\"%s\",\"gender\":\"FEMALE\",\"birthDate\":\"2001-02-03\",\"phoneNumber\":\"%s\"}"
                    .formatted(name, phone)));
  }

  private ResultActions registerProfile(String token, String name, String phone) throws Exception {
    return mvc.perform(
        post("/api/v1/members/me/profile")
            .header("Authorization", token)
            .contentType(MediaType.APPLICATION_JSON)
            .content(
                "{\"name\":\"%s\",\"gender\":\"FEMALE\",\"birthDate\":\"2001-02-03\",\"phoneNumber\":\"%s\",\"department\":\"YOUTH\"}"
                    .formatted(name, phone)));
  }

  private long id(ResultActions result) throws Exception {
    JsonNode body = om.readTree(result.andReturn().getResponse().getContentAsString());
    return body.path("data").path("requestId").asLong();
  }

  private Member member(MemberRole role, MemberStatus status) {
    Member m = Member.ofKakao(UUID.randomUUID().toString(), null);
    m.changeRole(role);
    m.changeStatus(status);
    return members.saveAndFlush(m);
  }

  private String token(Member m) {
    return "Bearer " + jwt.createAccessToken(m.getId(), m.getMemberRole());
  }

  private static String uniqueName() {
    return "신규청년" + SEQ.incrementAndGet();
  }

  private static String uniquePhone() {
    return "010-%04d-%04d".formatted(SEQ.incrementAndGet() % 10000, SEQ.incrementAndGet() % 10000);
  }
}
