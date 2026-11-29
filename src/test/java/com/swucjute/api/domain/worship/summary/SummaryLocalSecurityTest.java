package com.swucjute.api.domain.worship.summary;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(
    properties = {
      "SUMMARY_LOCAL_USERNAME=local-test-admin",
      "SUMMARY_LOCAL_PASSWORD=test-password-16-chars"
    })
@ActiveProfiles({"test", "summary-local"})
@AutoConfigureMockMvc
class SummaryLocalSecurityTest {
  @Autowired MockMvc mvc;

  @Test
  void explicitLocalCredentialsPermitManualCreationAndAnonymousWritesAreDenied() throws Exception {
    String body = "{\"sermonTitle\":\"수동 등록\",\"worshipAt\":\"2026-09-01T12:00:00\"}";
    mvc.perform(post("/api/v1/worships").contentType("application/json").content(body))
        .andExpect(status().isUnauthorized());
    mvc.perform(
            post("/api/v1/worships")
                .with(httpBasic("local-test-admin", "test-password-16-chars"))
                .contentType("application/json")
                .content(body))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.sermonTitle").value("수동 등록"));
  }

  @Test
  void productionProfileDoesNotAcceptLocalRoleShortcut() {
    var environment = new org.springframework.core.env.StandardEnvironment();
    environment.setActiveProfiles("summary-local", "prod");
    var repository = mock(com.swucjute.api.domain.member.repository.MemberRepository.class);
    var access = new WorshipAccess(repository, environment);
    var principal =
        org.springframework.security.core.userdetails.User.withUsername("local-test-admin")
            .password("fake")
            .roles("ADMIN")
            .build();
    var authentication =
        new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
            principal, "fake", principal.getAuthorities());
    assertThat(access.canManage(authentication)).isFalse();
    verifyNoInteractions(repository);
  }
}
