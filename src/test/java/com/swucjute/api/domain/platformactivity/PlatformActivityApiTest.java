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
import com.swucjute.api.domain.platform.repository.PlatformRepository;
import com.swucjute.api.domain.platformactivity.entity.PlatformActivity;
import com.swucjute.api.domain.platformactivity.repository.PlatformActivityRepository;
import com.swucjute.api.global.security.JwtTokenProvider;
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
  @Autowired PlatformActivityRepository activities;
  @Autowired JwtTokenProvider jwt;

  Member writer;
  Platform reading;
  Platform badminton;
  String token;

  @BeforeEach
  void setUp() {
    Member member = Member.ofKakao(UUID.randomUUID().toString(), null);
    member.changeStatus(MemberStatus.ACTIVE); // 권한 1단계: 좋아요·댓글은 승인된 회원만
    writer = members.save(member);
    token = "Bearer " + jwt.createAccessToken(writer.getId(), MemberRole.USER);
    reading = platforms.save(platform("독서 모임"));
    badminton = platforms.save(platform("배드민턴"));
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
  void writeRequiresAuthentication() throws Exception {
    mvc.perform(
            post("/api/v1/platform-activities")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"platformId\":" + reading.getId() + ",\"content\":\"x\"}"))
        .andExpect(status().isUnauthorized());
  }

  private long createActivity(Platform platform, String content) {
    return activities.save(PlatformActivity.create(platform, writer, null, content)).getId();
  }

  private Platform platform(String title) {
    return Platform.create(writer, title, null, null, null, null, null, null, null, null);
  }
}
