package com.swucjute.api.domain.member.dto.response;

import com.swucjute.api.domain.member.entity.BankName;
import com.swucjute.api.domain.member.entity.Department;
import com.swucjute.api.domain.member.entity.Gender;
import com.swucjute.api.domain.member.entity.Member;
import com.swucjute.api.domain.member.entity.MemberProfile;
import com.swucjute.api.domain.member.entity.MemberRole;
import com.swucjute.api.domain.member.entity.MemberStatus;
import com.swucjute.api.global.security.authz.Permission;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** 내 정보 전체 조회 응답 (마이페이지용). 프로필 미등록 회원은 {@code profile}이 null이다. */
public record MemberMeResponse(
    Long memberId,
    String email,
    MemberRole role,
    MemberStatus status,
    LocalDateTime lastLoginAt,
    boolean profileCompleted,
    ProfileInfo profile,
    /** 유효한 역할 코드 (예: SUPER_ADMIN, WORSHIP_MANAGER). */
    List<String> roles,
    /** 전역 권한. 프론트는 이 값으로 관리 메뉴를 보여주거나 숨긴다(실제 검사는 서버). */
    List<Permission> permissions) {

  public record ProfileInfo(
      String name,
      Gender gender,
      LocalDate birthDate,
      String phoneNumber,
      String profileImageUrl,
      Department department,
      String position,
      BankName bankName,
      String accountNumber) {

    private static ProfileInfo of(MemberProfile p) {
      return new ProfileInfo(
          p.getName(),
          p.getGender(),
          p.getBirthDate(),
          p.getPhoneNumber(),
          p.getProfileImageUrl(),
          p.getDepartment(),
          p.getPosition(),
          p.getBankName(),
          p.getAccountNumber());
    }
  }

  public static MemberMeResponse of(
      Member member, MemberProfile profile, List<String> roles, List<Permission> permissions) {
    return new MemberMeResponse(
        member.getId(),
        member.getEmail(),
        member.getMemberRole(),
        member.getStatus(),
        member.getLastLoginAt(),
        profile != null,
        profile == null ? null : ProfileInfo.of(profile),
        roles,
        permissions);
  }
}
