package com.swucjute.api.global.security;

import com.swucjute.api.domain.member.entity.MemberStatus;
import com.swucjute.api.domain.member.repository.MemberRepository;
import com.swucjute.api.domain.role.repository.RoleAssignmentRepository;
import com.swucjute.api.global.security.authz.Permission;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

/** 요청 헤더의 Bearer 액세스 토큰을 검증하고 SecurityContext에 인증 정보를 등록한다. 회원 역할·상태는 매 요청 DB에서 읽는다(PK 조회 1회). */
@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

  private static final String AUTHORIZATION_HEADER = "Authorization";
  private static final String BEARER_PREFIX = "Bearer ";

  private final JwtTokenProvider jwtTokenProvider;
  private final MemberRepository memberRepository;
  private final RoleAssignmentRepository assignments;

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {

    String token = resolveToken(request);
    if (token != null
        && jwtTokenProvider.validateToken(token)
        && SecurityContextHolder.getContext().getAuthentication() == null) {

      Long memberId = jwtTokenProvider.getMemberId(token);
      // 토큰의 role claim은 쓰지 않고 DB의 현재 역할·상태로 인증한다(권한 회수·차단 즉시 반영).
      // 탈퇴·삭제된 회원은 인증하지 않는다 → 보호 경로에서 401.
      memberRepository
          .findById(memberId)
          .filter(member -> !member.isWithdrawn())
          .ifPresent(
              member -> {
                // 권한은 역할표(member_roles → role_permissions)에서 매 요청 읽는다. 승인된 회원만 권한을 가진다.
                Set<Permission> permissions =
                    member.getStatus() == MemberStatus.ACTIVE
                        ? assignments.findActiveGlobalPermissions(
                            member.getId(), LocalDateTime.now())
                        : Set.of();
                MemberPrincipal principal =
                    new MemberPrincipal(member.getId(), member.getStatus(), permissions);
                var authorities =
                    permissions.stream().map(p -> new SimpleGrantedAuthority(p.name())).toList();
                var authentication =
                    new UsernamePasswordAuthenticationToken(principal, null, authorities);
                authentication.setDetails(
                    new WebAuthenticationDetailsSource().buildDetails(request));
                SecurityContextHolder.getContext().setAuthentication(authentication);
              });
    }
    filterChain.doFilter(request, response);
  }

  private String resolveToken(HttpServletRequest request) {
    String bearer = request.getHeader(AUTHORIZATION_HEADER);
    if (StringUtils.hasText(bearer) && bearer.startsWith(BEARER_PREFIX)) {
      return bearer.substring(BEARER_PREFIX.length());
    }
    return null;
  }
}
