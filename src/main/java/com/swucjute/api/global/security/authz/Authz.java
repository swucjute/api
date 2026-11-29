package com.swucjute.api.global.security.authz;

import com.swucjute.api.domain.member.entity.Member;
import com.swucjute.api.domain.member.entity.MemberRole;
import com.swucjute.api.domain.member.entity.MemberStatus;
import com.swucjute.api.global.security.MemberPrincipal;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * 권한 검사 단일 진입점. 컨트롤러는 {@code @PreAuthorize("@authz.can('권한코드')")}, 서비스는 {@link #has(Member,
 * Permission)}을 사용한다.
 *
 * <p>principal의 역할·상태는 요청 시점의 DB 값이므로(JwtAuthenticationFilter), 권한 회수·차단이 즉시 반영된다. 승인(ACTIVE)되지 않은
 * 회원은 어떤 권한도 갖지 않는다.
 */
@Component("authz")
public class Authz {

  /** 권한 1단계: 역할 → 권한 매핑. 모든 관리 권한은 최고관리자(ADMIN)에게만 있다. 2단계에서 DB 역할표로 교체한다. */
  private static final Map<MemberRole, Set<Permission>> GRANTS = new EnumMap<>(MemberRole.class);

  static {
    GRANTS.put(MemberRole.ADMIN, EnumSet.allOf(Permission.class));
  }

  /** SpEL용: {@code @authz.can('PLATFORM_REVIEW')}. 현재 요청의 인증 정보로 검사한다. */
  public boolean can(String permission) {
    return can(
        SecurityContextHolder.getContext().getAuthentication(), Permission.valueOf(permission));
  }

  public boolean can(Authentication authentication, Permission permission) {
    if (authentication == null
        || !(authentication.getPrincipal() instanceof MemberPrincipal principal)) {
      return false;
    }
    return principal.isActive() && granted(principal.role(), permission);
  }

  public boolean has(Member member, Permission permission) {
    return member != null
        && !member.isWithdrawn()
        && member.getStatus() == MemberStatus.ACTIVE
        && granted(member.getMemberRole(), permission);
  }

  private static boolean granted(MemberRole role, Permission permission) {
    return role != null && GRANTS.getOrDefault(role, Set.of()).contains(permission);
  }
}
