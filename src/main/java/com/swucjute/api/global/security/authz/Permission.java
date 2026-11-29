package com.swucjute.api.global.security.authz;

/**
 * 서버가 검사하는 업무 권한 코드. 컨트롤러는 역할이 아니라 이 코드로 검사한다:
 * {@code @PreAuthorize("@authz.can('PLATFORM_REVIEW')")}.
 *
 * <p>어떤 역할이 어떤 권한을 갖는지는 DB 역할표(roles·role_permissions)가 정하고, 회원은 member_roles로 역할을 받는다. 새 기능의 권한은
 * 여기에 코드를 추가하고 역할표에서 연결한다.
 */
public enum Permission {
  MEMBER_MANAGE("회원 관리", "회원 목록·상세 조회, 소속·상태 변경(가입 승인 포함)"),
  CHURCH_REGISTRATION_REVIEW("교적 등록 검토", "교적 등록 요청 승인·거절"),
  PLATFORM_REVIEW("플랫폼 승인", "플랫폼 개설 승인·반려, 대기·반려 플랫폼 조회"),
  PLATFORM_MANAGE_ANY("플랫폼 전체 관리", "소유자가 아니어도 모든 플랫폼 수정·삭제·운영상태·멤버 관리"),
  WORSHIP_MANAGE("예배 관리", "예배 등록·수정·삭제, 설교 요약·카드뉴스·영상 탐색 관리"),
  ROLE_MANAGE("역할 관리", "역할 생성·권한 편집, 회원 역할 부여·회수, 권한 이력 조회");

  private final String label;
  private final String description;

  Permission(String label, String description) {
    this.label = label;
    this.description = description;
  }

  public String getLabel() {
    return label;
  }

  public String getDescription() {
    return description;
  }
}
