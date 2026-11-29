package com.swucjute.api.global.security.authz;

import com.swucjute.api.domain.member.entity.Member;
import com.swucjute.api.domain.member.entity.MemberStatus;
import com.swucjute.api.domain.role.repository.RoleAssignmentRepository;
import com.swucjute.api.global.security.MemberPrincipal;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * 권한 검사 단일 진입점. 컨트롤러는 {@code @PreAuthorize("@authz.can('권한코드')")}, 서비스는 {@link #has(Member,
 * Permission)}을 사용한다.
 *
 * <p>권한은 DB 역할표에서 온다: member_roles(회원↔역할) → role_permissions(역할↔권한). 요청 중 principal의 권한은 인증 필터가 매
 * 요청 DB에서 읽은 값이므로 부여·회수가 다음 요청부터 반영된다. 승인(ACTIVE)되지 않은 회원은 어떤 권한도 갖지 않는다.
 */
@Component("authz")
@RequiredArgsConstructor
public class Authz {

  private final RoleAssignmentRepository assignments;

  /** SpEL용: {@code @authz.can('PLATFORM_REVIEW')}. 현재 요청의 인증 정보로 검사한다. */
  public boolean can(String permission) {
    return can(
        SecurityContextHolder.getContext().getAuthentication(), Permission.valueOf(permission));
  }

  public boolean can(Authentication authentication, Permission permission) {
    return authentication != null
        && authentication.getPrincipal() instanceof MemberPrincipal principal
        && principal.has(permission);
  }

  /** 서비스용: 엔티티로 검사(요청 principal이 아닌 다른 회원 검사 등). */
  public boolean has(Member member, Permission permission) {
    return member != null
        && !member.isWithdrawn()
        && member.getStatus() == MemberStatus.ACTIVE
        && assignments
            .findActiveGlobalPermissions(member.getId(), LocalDateTime.now())
            .contains(permission);
  }
}
