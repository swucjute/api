package com.swucjute.api.global.security.authz;

/**
 * 서버가 검사하는 업무 권한 코드. 컨트롤러는 역할(ADMIN 등)이 아니라 이 코드로 검사한다:
 * {@code @PreAuthorize("@authz.can('PLATFORM_REVIEW')")}.
 *
 * <p>권한 1단계에서는 모든 코드를 최고관리자(현재 {@code MemberRole.ADMIN})에 매핑한다. 권한 2단계에서 역할·권한표(DB)로 교체하면 컨트롤러 코드는
 * 그대로 두고 매핑만 바뀐다.
 */
public enum Permission {
  /** 회원 목록·상세 조회, 소속·상태 변경(가입 승인 포함). */
  MEMBER_MANAGE,
  /** 교적 등록 요청 검토(승인·거절). */
  CHURCH_REGISTRATION_REVIEW,
  /** 플랫폼 개설 승인·반려. */
  PLATFORM_REVIEW,
  /** 소유자가 아니어도 모든 플랫폼 수정·삭제·운영상태·멤버 관리. */
  PLATFORM_MANAGE_ANY,
  /** 예배 등록·수정·삭제, 설교 요약·카드뉴스·영상 탐색 관리. */
  WORSHIP_MANAGE
}
