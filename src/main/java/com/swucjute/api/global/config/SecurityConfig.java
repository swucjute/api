package com.swucjute.api.global.config;

import com.swucjute.api.domain.auth.oauth.KakaoOAuth2UserService;
import com.swucjute.api.domain.auth.oauth.OAuth2LoginFailureHandler;
import com.swucjute.api.domain.auth.oauth.OAuth2LoginSuccessHandler;
import com.swucjute.api.domain.member.entity.MemberStatus;
import com.swucjute.api.global.security.JwtAuthenticationEntryPoint;
import com.swucjute.api.global.security.JwtAuthenticationFilter;
import com.swucjute.api.global.security.MemberAccessDeniedHandler;
import com.swucjute.api.global.security.MemberPrincipal;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

  private final JwtAuthenticationFilter jwtAuthenticationFilter;
  private final JwtAuthenticationEntryPoint jwtAuthenticationEntryPoint;
  private final MemberAccessDeniedHandler memberAccessDeniedHandler;
  private final KakaoOAuth2UserService kakaoOAuth2UserService;
  private final OAuth2LoginSuccessHandler oAuth2LoginSuccessHandler;
  private final OAuth2LoginFailureHandler oAuth2LoginFailureHandler;
  private final AppProperties appProperties;

  @Bean
  public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
    http.csrf(csrf -> csrf.disable())
        .cors(cors -> cors.configurationSource(corsConfigurationSource()))
        .formLogin(form -> form.disable())
        .httpBasic(basic -> basic.disable())
        // OAuth2 인가 요청/콜백 처리에만 세션이 필요하므로 IF_REQUIRED. API 인증은 JWT로 무상태 처리.
        .sessionManagement(
            session -> session.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED))
        .authorizeHttpRequests(
            auth ->
                auth.requestMatchers(
                        "/api/v1/auth/refresh",
                        "/oauth2/**",
                        "/login/oauth2/**",
                        "/swagger-ui/**",
                        "/swagger-ui.html",
                        "/v3/api-docs/**",
                        "/actuator/health")
                    .permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/v1/worships/**")
                    .permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/v1/home/**", "/api/v1/home")
                    .permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/v1/platforms", "/api/v1/platforms/*")
                    .permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/v1/platform-activities/**")
                    .permitAll()
                    // 승인 대기(PENDING) 회원도 쓸 수 있는 경로: 내 정보·프로필 등록·교적 조회/등록 요청·탈퇴·로그아웃
                    .requestMatchers(
                        HttpMethod.GET,
                        "/api/v1/members/me",
                        "/api/v1/members/me/summary",
                        "/api/v1/members/church-lookup")
                    .access(ACTIVE_OR_PENDING)
                    .requestMatchers(
                        HttpMethod.POST, "/api/v1/members/me/profile", "/api/v1/auth/logout")
                    .access(ACTIVE_OR_PENDING)
                    .requestMatchers(HttpMethod.PUT, "/api/v1/members/me")
                    .access(ACTIVE_OR_PENDING)
                    .requestMatchers(HttpMethod.DELETE, "/api/v1/members/me")
                    .access(ACTIVE_OR_PENDING)
                    .requestMatchers(
                        "/api/v1/members/me/church-registration-requests",
                        "/api/v1/members/me/church-registration-requests/**")
                    .access(ACTIVE_OR_PENDING)
                    // 그 외 보호 경로는 승인된(ACTIVE) 회원만. 차단·비활성 회원은 403, 비로그인은 401.
                    .anyRequest()
                    .access(ACTIVE_ONLY))
        .oauth2Login(
            oauth ->
                oauth
                    .userInfoEndpoint(userInfo -> userInfo.userService(kakaoOAuth2UserService))
                    .successHandler(oAuth2LoginSuccessHandler)
                    .failureHandler(oAuth2LoginFailureHandler))
        .exceptionHandling(
            handling ->
                handling
                    .authenticationEntryPoint(jwtAuthenticationEntryPoint)
                    .accessDeniedHandler(memberAccessDeniedHandler))
        .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

    return http.build();
  }

  private static final AuthorizationManager<RequestAuthorizationContext> ACTIVE_ONLY =
      memberStatusIn(Set.of(MemberStatus.ACTIVE));
  private static final AuthorizationManager<RequestAuthorizationContext> ACTIVE_OR_PENDING =
      memberStatusIn(Set.of(MemberStatus.ACTIVE, MemberStatus.PENDING));

  /** 인증된 회원이고, DB의 현재 상태가 allowed 중 하나일 때만 허용한다. */
  private static AuthorizationManager<RequestAuthorizationContext> memberStatusIn(
      Set<MemberStatus> allowed) {
    return (authentication, context) -> {
      Authentication auth = authentication.get();
      boolean granted =
          auth != null
              && auth.getPrincipal() instanceof MemberPrincipal principal
              && allowed.contains(principal.status());
      return new AuthorizationDecision(granted);
    };
  }

  @Bean
  public PasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder();
  }

  private CorsConfigurationSource corsConfigurationSource() {
    CorsConfiguration configuration = new CorsConfiguration();
    configuration.setAllowedOrigins(List.of(appProperties.frontendBaseUrl()));
    configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
    configuration.setAllowedHeaders(List.of("Authorization", "Content-Type"));

    UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
    source.registerCorsConfiguration("/**", configuration);
    return source;
  }
}
