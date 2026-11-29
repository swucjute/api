package com.swucjute.api.global.security;

import com.swucjute.api.domain.member.entity.MemberStatus;
import com.swucjute.api.global.security.authz.Permission;
import java.util.Set;
import org.springframework.security.core.AuthenticatedPrincipal;

/**
 * 인증된 회원 정보를 담는 principal. 컨트롤러에서 {@code @AuthenticationPrincipal MemberPrincipal principal}로 주입받아
 * {@code principal.memberId()}로 접근한다.
 *
 * <p>status·permissions는 토큰이 아니라 <b>요청 시점의 DB 값</b>이다(JwtAuthenticationFilter). permissions는 회원이 받은
 * 역할의 전역(GLOBAL) 권한 합집합이며, 승인(ACTIVE)되지 않은 회원은 비어 있다.
 */
public record MemberPrincipal(Long memberId, MemberStatus status, Set<Permission> permissions)
    implements AuthenticatedPrincipal {

  public boolean isActive() {
    return status == MemberStatus.ACTIVE;
  }

  public boolean has(Permission permission) {
    return isActive() && permissions.contains(permission);
  }

  @Override
  public String getName() {
    return String.valueOf(memberId);
  }
}
