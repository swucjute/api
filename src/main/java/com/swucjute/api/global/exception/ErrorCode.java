package com.swucjute.api.global.exception;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum ErrorCode {

  // Common
  INVALID_INPUT(400, "잘못된 입력입니다"),
  UNAUTHORIZED(401, "인증이 필요합니다"),
  FORBIDDEN(403, "접근 권한이 없습니다"),
  ROLE_NOT_FOUND(404, "역할을 찾을 수 없습니다"),
  ROLE_ASSIGNMENT_NOT_FOUND(404, "역할 부여 내역을 찾을 수 없습니다"),
  ROLE_CODE_DUPLICATED(409, "이미 있는 역할 코드입니다"),
  ROLE_ALREADY_GRANTED(409, "이미 부여된 역할입니다"),
  ROLE_PROTECTED(403, "보호 역할은 변경할 수 없습니다"),
  ROLE_PROTECTED_GRANT_DENIED(403, "보호 역할은 최고관리자만 부여·회수할 수 있습니다"),
  ROLE_SELF_GRANT_DENIED(403, "자기 자신의 역할은 바꿀 수 없습니다"),
  ROLE_PERMISSION_ESCALATION(403, "자신에게 없는 권한은 역할에 넣을 수 없습니다"),
  ROLE_IN_USE(409, "부여 이력이 있는 역할은 삭제할 수 없습니다. 권한을 비워 두세요"),
  LAST_SUPER_ADMIN(409, "마지막 최고관리자는 회수하거나 비활성화할 수 없습니다"),
  MEMBER_APPROVAL_REQUIRED(403, "관리자 승인 후 이용할 수 있습니다"),
  MEMBER_NOT_ACTIVE(403, "이용이 제한된 계정입니다"),
  NOT_FOUND(404, "리소스를 찾을 수 없습니다"),
  NOT_IMPLEMENTED(501, "아직 구현되지 않은 API입니다"),
  INTERNAL_ERROR(500, "서버 내부 오류입니다"),

  // Auth
  INVALID_TOKEN(401, "유효하지 않은 토큰입니다"),
  EXPIRED_TOKEN(401, "만료된 토큰입니다"),
  OAUTH_PROVIDER_ERROR(401, "소셜 로그인 인증에 실패했습니다"),

  // Member
  MEMBER_NOT_FOUND(404, "회원을 찾을 수 없습니다"),
  CHURCH_MEMBER_NOT_FOUND(404, "조회 결과가 없습니다. 교적 등록을 요청해주세요"),
  DUPLICATE_EMAIL(409, "이미 사용 중인 이메일입니다"),
  PROFILE_NOT_FOUND(404, "프로필이 등록되지 않았습니다"),
  PROFILE_ALREADY_EXISTS(409, "이미 프로필이 등록된 회원입니다"),
  CHURCH_MEMBER_ALREADY_LINKED(409, "이미 다른 회원이 등록한 교적입니다"),
  CHURCH_MEMBER_ALREADY_EXISTS(409, "이미 교적에 등록되어 있습니다. 프로필 등록을 진행해주세요"),
  CHURCH_REGISTRATION_NOT_FOUND(404, "교적 등록 요청을 찾을 수 없습니다"),
  CHURCH_REGISTRATION_ALREADY_PENDING(409, "처리 대기 중인 교적 등록 요청이 있습니다"),
  CHURCH_REGISTRATION_NOT_PENDING(409, "대기 중인 요청만 처리할 수 있습니다"),
  CELL_NOT_FOUND(404, "셀을 찾을 수 없습니다"),
  INVALID_DEPARTMENT(400, "유효하지 않은 소속입니다"),
  INVALID_STATUS(400, "유효하지 않은 회원 상태입니다"),
  INVALID_GENDER(400, "유효하지 않은 성별입니다"),

  // Worship
  WORSHIP_NOT_FOUND(404, "예배를 찾을 수 없습니다"),
  SUMMARY_NOT_CONFIGURED(503, "AI 모델 설정이 필요합니다"),
  SUMMARY_NOT_FOUND(404, "예배 요약을 찾을 수 없습니다"),
  SUMMARY_ALREADY_PROCESSING(409, "이미 요약 처리 중입니다"),
  CAPTION_NOT_FOUND(404, "자막을 찾을 수 없습니다"),
  GEMINI_CALL_FAILED(502, "요약 모델 호출에 실패했습니다"),

  // Platform
  PLATFORM_NOT_FOUND(404, "플랫폼을 찾을 수 없습니다"),
  PLATFORM_MEMBER_NOT_FOUND(404, "플랫폼 멤버를 찾을 수 없습니다"),
  PLATFORM_MEMBER_ALREADY_EXISTS(409, "이미 플랫폼에 참여 중이거나 신청한 회원입니다"),
  INVALID_APPROVAL_STATUS(400, "유효하지 않은 승인 상태입니다"),
  INVALID_OPERATING_STATUS(400, "유효하지 않은 운영 상태입니다"),
  PLATFORM_NOT_JOINABLE(400, "가입 신청을 받지 않는 플랫폼입니다"),
  INVALID_PLATFORM_MEMBER_STATUS(400, "유효하지 않은 멤버 상태입니다"),
  PLATFORM_OWNER_CANNOT_LEAVE(400, "소유자는 탈퇴하거나 상태를 변경할 수 없습니다"),
  PLATFORM_NOT_APPROVED(400, "승인되지 않은 플랫폼입니다"),
  PLATFORM_ACTIVITY_MEMBER_ONLY(403, "플랫폼 멤버만 활동 기록을 작성할 수 있습니다"),

  // Home
  NOTICE_NOT_FOUND(404, "공지를 찾을 수 없습니다"),
  SCHEDULE_NOT_FOUND(404, "일정을 찾을 수 없습니다");

  private final int status;
  private final String message;
}
