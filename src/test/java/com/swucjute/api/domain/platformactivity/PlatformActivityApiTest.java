package com.swucjute.api.domain.platformactivity;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.swucjute.api.domain.member.entity.Member;
import com.swucjute.api.domain.member.entity.MemberRole;
import com.swucjute.api.domain.member.entity.MemberStatus;
import com.swucjute.api.domain.member.repository.MemberRepository;
import com.swucjute.api.domain.platform.entity.Platform;
import com.swucjute.api.domain.platform.entity.PlatformApprovalStatus;
import com.swucjute.api.domain.platform.entity.PlatformMember;
import com.swucjute.api.domain.platform.repository.PlatformRepository;
import com.swucjute.api.domain.platformactivity.entity.PlatformActivity;
import com.swucjute.api.domain.platformactivity.repository.PlatformActivityRepository;
import com.swucjute.api.global.security.JwtTokenProvider;
import java.time.LocalDateTime;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PlatformActivityApiTest {

  @Autowired MockMvc mvc;
  @Autowired MemberRepository members;
  @Autowired PlatformRepository platforms;
  @Autowired com.swucjute.api.domain.platform.repository.PlatformMemberRepository platformMembers;
  @Autowired PlatformActivityRepository activities;
  @Autowired JwtTokenProvider jwt;

  Member writer;
  Platform reading;
  Platform badminton;
  String token;

  @BeforeEach
  void setUp() {
    writer = members.save(activeMember());
    token = "Bearer " + jwt.createAccessToken(writer.getId(), MemberRole.USER);
    reading = platform("독서 모임");
    badminton = platform("배드민턴");
  }

  @Test
  void listIncludesPlatformAndFiltersByPlatform() throws Exception {
    long readingPost = createActivity(reading, "첫 모임");
    createActivity(badminton, "장소 섭외");

    mvc.perform(get("/api/v1/platform-activities").param("platformId", reading.getId().toString()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.content.length()").value(1))
        .andExpect(jsonPath("$.data.content[0].id").value(readingPost))
        .andExpect(jsonPath("$.data.content[0].platformId").value(reading.getId()))
        .andExpect(jsonPath("$.data.content[0].platformTitle").value("독서 모임"))
        .andExpect(jsonPath("$.data.content[0].likedByMe").value(false));
  }

  @Test
  void likedByMeReflectsViewerAndIsFalseForAnonymous() throws Exception {
    long id = createActivity(reading, "좋아요 테스트");

    mvc.perform(post("/api/v1/platform-activities/{id}/likes", id).header("Authorization", token))
        .andExpect(status().isOk());

    mvc.perform(get("/api/v1/platform-activities/{id}", id).header("Authorization", token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.likedByMe").value(true))
        .andExpect(jsonPath("$.data.likeCount").value(1))
        .andExpect(jsonPath("$.data.platformTitle").value("독서 모임"));

    mvc.perform(
            get("/api/v1/platform-activities")
                .param("platformId", reading.getId().toString())
                .header("Authorization", token))
        .andExpect(jsonPath("$.data.content[0].likedByMe").value(true));

    // 공개 GET: 토큰 없이도 조회되고 likedByMe는 false
    mvc.perform(get("/api/v1/platform-activities/{id}", id))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.likedByMe").value(false));

    mvc.perform(delete("/api/v1/platform-activities/{id}/likes", id).header("Authorization", token))
        .andExpect(status().isOk());
    mvc.perform(get("/api/v1/platform-activities/{id}", id).header("Authorization", token))
        .andExpect(jsonPath("$.data.likedByMe").value(false))
        .andExpect(jsonPath("$.data.likeCount").value(0));
  }

  @Test
  void commentIsReturnedInDetail() throws Exception {
    long id = createActivity(reading, "댓글 테스트");

    mvc.perform(
            post("/api/v1/platform-activities/{id}/comments", id)
                .header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"content\":\"좋아요!\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.content").value("좋아요!"));

    mvc.perform(get("/api/v1/platform-activities/{id}", id))
        .andExpect(jsonPath("$.data.commentCount").value(1))
        .andExpect(jsonPath("$.data.comments[0].content").value("좋아요!"));
  }

  @Test
  void onlyApprovedPlatformMembersCanPost() throws Exception {
    Member outsider = members.save(activeMember());
    String outsiderToken = "Bearer " + jwt.createAccessToken(outsider.getId(), MemberRole.USER);
    String body = "{\"platformId\":" + reading.getId() + ",\"content\":\"글\"}";

    mvc.perform(
            post("/api/v1/platform-activities")
                .header("Authorization", outsiderToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.message").value("플랫폼 멤버만 활동 기록을 작성할 수 있습니다"));

    mvc.perform(
            post("/api/v1/platform-activities")
                .header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
        .andExpect(status().isOk());
  }

  @Test
  void activitiesOfRejectedPlatformAreHidden() throws Exception {
    createActivity(badminton, "반려될 플랫폼 글");
    badminton.changeApprovalStatus(PlatformApprovalStatus.REJECTED);
    platforms.saveAndFlush(badminton);

    mvc.perform(
            get("/api/v1/platform-activities").param("platformId", badminton.getId().toString()))
        .andExpect(jsonPath("$.data.content.length()").value(0));
  }

  @Test
  void writeRequiresAuthentication() throws Exception {
    mvc.perform(
            post("/api/v1/platform-activities")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"platformId\":" + reading.getId() + ",\"content\":\"x\"}"))
        .andExpect(status().isUnauthorized());
  }

  private static Member activeMember() {
    Member member = Member.ofKakao(UUID.randomUUID().toString(), null);
    member.changeStatus(MemberStatus.ACTIVE); // 권한 1단계: 쓰기는 승인된 회원만
    return member;
  }

  private long createActivity(Platform platform, String content) {
    return activities.save(PlatformActivity.create(platform, writer, null, content)).getId();
  }

  /** 승인된 플랫폼 (활동 피드는 승인된 플랫폼 글만 보인다). 작성자는 플랫폼 멤버로 등록한다. */
  private Platform platform(String title) {
    Platform p = Platform.create(writer, title, null, null, null, null, null, null, null, null);
    p.changeApprovalStatus(PlatformApprovalStatus.APPROVED);
    Platform saved = platforms.save(p);
    platformMembers.save(PlatformMember.createOwner(saved, writer, LocalDateTime.now()));
    return saved;
  }
}
