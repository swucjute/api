package com.swucjute.api.global.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.swucjute.api.domain.member.entity.Member;
import com.swucjute.api.domain.member.entity.MemberRole;
import com.swucjute.api.domain.member.repository.MemberRepository;
import com.swucjute.api.global.security.JwtTokenProvider;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/** 프론트(Orval)가 의존하는 API 계약 회귀 방지. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ApiContractTest {

  @Autowired MockMvc mvc;
  @Autowired MemberRepository members;
  @Autowired JwtTokenProvider jwt;

  @Test
  void openApiUsesBearerAuthSchemeAndTypedSummaryResponses() throws Exception {
    String spec =
        mvc.perform(get("/v3/api-docs"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.components.securitySchemes.BearerAuth.scheme").value("bearer"))
            .andReturn()
            .getResponse()
            .getContentAsString();
    assertThat(spec).doesNotContain("Bearer Token");
    // 설교 요약·영상 탐색·회원 관리 응답이 구체 타입으로 노출된다
    assertThat(spec)
        .contains(
            "ApiResponsePublicSummaryResponse",
            "ApiResponseYoutubeDiscoveryStatusResponse",
            "ApiResponseSummaryAdministrationResponse",
            "ApiResponsePageResponseMemberListItemResponse");
  }

  @Test
  void churchLookupRejectsBlankName() throws Exception {
    Member m = members.saveAndFlush(Member.ofKakao(UUID.randomUUID().toString(), null));
    mvc.perform(
            get("/api/v1/members/church-lookup")
                .param("name", " ")
                .param("birthDate", "2000-01-01")
                .param("phoneNumber", "010-1234-5678")
                .header(
                    "Authorization", "Bearer " + jwt.createAccessToken(m.getId(), MemberRole.USER)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value("이름은 필수입니다"));
  }
}
