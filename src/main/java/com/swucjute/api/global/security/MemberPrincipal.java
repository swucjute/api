package com.swucjute.api.global.security;

import com.swucjute.api.domain.member.entity.MemberRole;
import com.swucjute.api.domain.member.entity.MemberStatus;
import org.springframework.security.core.AuthenticatedPrincipal;

/**
 * 인증된 회원 정보를 담는 principal. 컨트롤러에서 {@code @AuthenticationPrincipal MemberPrincipal principal}로 주입받아
 * {@code principal.memberId()}로 접근한다.
 *
 * <p>role·status는 토큰이 아니라 <b>요청 시점의 DB 값</b>이다(JwtAuthenticationFilter에서 조회). 따라서 권한 회수·차단이 다음 요청부터
 * 즉시 반영된다.
 *
 * <p>{@link AuthenticatedPrincipal#getName()}은 memberId 문자열을 반환하므로 {@code
 * Authentication.getName()}으로도 회원 ID를 얻을 수 있다.
 */
public record MemberPrincipal(Long memberId, MemberRole role, MemberStatus status)
    implements AuthenticatedPrincipal {

  public boolean isActive() {
    return status == MemberStatus.ACTIVE;
  }

  @Override
  public String getName() {
    return String.valueOf(memberId);
  }
}
