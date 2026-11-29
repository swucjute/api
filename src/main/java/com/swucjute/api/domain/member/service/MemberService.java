package com.swucjute.api.domain.member.service;

import com.swucjute.api.domain.auth.repository.RefreshTokenRepository;
import com.swucjute.api.domain.member.dto.request.MemberProfileRegisterRequest;
import com.swucjute.api.domain.member.dto.request.MemberUpdateRequest;
import com.swucjute.api.domain.member.dto.response.ChurchLookupResponse;
import com.swucjute.api.domain.member.dto.response.MemberMeResponse;
import com.swucjute.api.domain.member.dto.response.MemberProfileResponse;
import com.swucjute.api.domain.member.dto.response.MemberSummaryResponse;
import com.swucjute.api.domain.member.entity.ChurchMember;
import com.swucjute.api.domain.member.entity.ChurchRegistrationRequest;
import com.swucjute.api.domain.member.entity.ChurchRegistrationStatus;
import com.swucjute.api.domain.member.entity.Department;
import com.swucjute.api.domain.member.entity.Gender;
import com.swucjute.api.domain.member.entity.Member;
import com.swucjute.api.domain.member.entity.MemberProfile;
import com.swucjute.api.domain.member.entity.MemberStatus;
import com.swucjute.api.domain.member.repository.ChurchMemberRepository;
import com.swucjute.api.domain.member.repository.ChurchRegistrationRequestRepository;
import com.swucjute.api.domain.member.repository.MemberProfileRepository;
import com.swucjute.api.domain.member.repository.MemberRepository;
import com.swucjute.api.domain.role.repository.RoleAssignmentRepository;
import com.swucjute.api.domain.role.service.RoleService;
import com.swucjute.api.global.exception.CustomException;
import com.swucjute.api.global.exception.ErrorCode;
import com.swucjute.api.global.security.authz.Permission;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 로그인한 본인의 회원/프로필 관리. 관리자 기능은 {@link MemberAdminService}로 분리되어 있다. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MemberService {

  private final MemberRepository memberRepository;
  private final MemberProfileRepository memberProfileRepository;
  private final RefreshTokenRepository refreshTokenRepository;
  private final ChurchMemberRepository churchMemberRepository;
  private final RoleAssignmentRepository roleAssignmentRepository;
  private final RoleService roleService;
  private final ChurchRegistrationRequestRepository churchRegistrationRequestRepository;

  /**
   * 카카오 로그인 후 초기 프로필 등록. 회원당 1회만 가능하다. 소속이 청년(YOUTH)이면 이름(포함 일치)·생년월일·전화번호가 모두 일치하는
   * 교적부(ChurchMember)가 있어야만 등록할 수 있고(교적 등록 요청이 승인된 회원은 그 교적으로 연결)(없으면 CHURCH_MEMBER_NOT_FOUND, 이미
   * 다른 회원이 연결한 교적이면 CHURCH_MEMBER_ALREADY_LINKED), 등록과 동시에 회원 상태를 ACTIVE로 활성화한다. 그 외 소속(교역자/코치 등)은
   * 교적부 매칭 없이 등록되며 관리자 승인을 위해 PENDING을 유지한다.
   */
  @Transactional
  public MemberMeResponse registerProfile(Long memberId, MemberProfileRegisterRequest request) {
    Member member = findActiveMember(memberId);
    if (memberProfileRepository.existsByMember(member)) {
      throw new CustomException(ErrorCode.PROFILE_ALREADY_EXISTS);
    }

    Gender requestedGender = parseEnum(Gender.class, request.gender(), ErrorCode.INVALID_GENDER);
    Department department = request.department();

    // 청년(YOUTH)일 때만 교적부 매칭이 필수이며, 매칭되면 연결하고 회원을 바로 활성화한다.
    ChurchMember churchMember = null;
    if (department == Department.YOUTH) {
      // 교적 등록 요청이 승인된 회원은 그 교적으로 정확히 연결하고, 아니면 이름·생년월일/전화번호로 매칭한다.
      churchMember =
          churchRegistrationRequestRepository
              .findFirstByMemberIdAndStatusOrderByIdDesc(
                  member.getId(), ChurchRegistrationStatus.APPROVED)
              .map(ChurchRegistrationRequest::getChurchMember)
              .orElseGet(
                  () ->
                      churchMemberRepository
                          .findExactMatches(
                              request.name().trim(), request.birthDate(), request.phoneNumber())
                          .stream()
                          .findFirst()
                          .orElseThrow(
                              () -> new CustomException(ErrorCode.CHURCH_MEMBER_NOT_FOUND)));
      if (memberProfileRepository.findByChurchMember(churchMember).isPresent()) {
        throw new CustomException(ErrorCode.CHURCH_MEMBER_ALREADY_LINKED);
      }
      member.changeStatus(MemberStatus.ACTIVE);
    }

    // 성별: 요청값 우선, 없으면 연결된 교적의 성별(청년 조회 화면은 성별을 묻지 않는다)
    Gender gender =
        requestedGender != null
            ? requestedGender
            : churchMember == null ? null : churchMember.getGender();
    if (gender == null) {
      throw new CustomException(ErrorCode.INVALID_GENDER);
    }
    if (churchMember != null) {
      churchMember.assignGenderIfAbsent(gender);
    }

    MemberProfile profile =
        MemberProfile.create(
            member,
            request.name(),
            gender,
            request.birthDate(),
            request.phoneNumber(),
            request.profileImageUrl(),
            department,
            request.position(),
            request.bankName(),
            request.accountNumber(),
            churchMember);
    memberProfileRepository.save(profile);

    return toMeResponse(member, profile);
  }

  /** 내 정보 전체 조회. 프로필 미등록 회원은 profileCompleted=false로 응답한다. */
  public MemberMeResponse getMyProfile(Long memberId) {
    Member member = findActiveMember(memberId);
    MemberProfile profile = memberProfileRepository.findByMember(member).orElse(null);
    return toMeResponse(member, profile);
  }

  /** 내 정보 요약 조회 (홈/헤더용 경량 응답). */
  public MemberSummaryResponse getMySummary(Long memberId) {
    Member member = findActiveMember(memberId);
    MemberProfile profile = memberProfileRepository.findByMember(member).orElse(null);
    return MemberSummaryResponse.of(member, profile);
  }

  /** 내 정보 수정. 실명/성별은 변경하지 않으며, 프로필이 등록된 회원만 수정할 수 있다. */
  @Transactional
  public MemberProfileResponse updateMyProfile(Long memberId, MemberUpdateRequest request) {
    Member member = findActiveMember(memberId);
    MemberProfile profile =
        memberProfileRepository
            .findByMember(member)
            .orElseThrow(() -> new CustomException(ErrorCode.PROFILE_NOT_FOUND));

    profile.updateContact(
        request.birthDate(),
        request.phoneNumber(),
        request.profileImageUrl(),
        request.bankName(),
        request.accountNumber());
    return MemberProfileResponse.of(profile);
  }

  /**
   * 청년부 등록 조회. 이름·생년월일·전화번호가 모두 일치하는 교적이 있는지만 알려준다(개인정보 미반환). 없으면 CHURCH_MEMBER_NOT_FOUND → 프론트는 교적
   * 등록 요청으로 안내한다.
   */
  public ChurchLookupResponse lookupChurchMember(
      String name, LocalDate birthDate, String phoneNumber) {
    if (churchMemberRepository.findExactMatches(name.trim(), birthDate, phoneNumber).isEmpty()) {
      throw new CustomException(ErrorCode.CHURCH_MEMBER_NOT_FOUND);
    }
    return new ChurchLookupResponse(true);
  }

  /** 회원 탈퇴 (soft delete). status=WITHDRAWN, deleted_at 기록 후 리프레시 토큰을 폐기한다. */
  @Transactional
  public Void withdrawMe(Long memberId) {
    Member member = findActiveMember(memberId);
    roleService.requireNotLastSuperAdmin(memberId);
    member.withdraw(LocalDateTime.now());
    refreshTokenRepository
        .findByMember(member)
        .ifPresent(token -> token.revoke(LocalDateTime.now()));
    return null;
  }

  private Member findActiveMember(Long memberId) {
    return memberRepository
        .findById(memberId)
        .filter(m -> !m.isWithdrawn())
        .orElseThrow(() -> new CustomException(ErrorCode.MEMBER_NOT_FOUND));
  }

  private static <E extends Enum<E>> E parseEnum(Class<E> type, String value, ErrorCode error) {
    if (value == null || value.isBlank()) {
      return null;
    }
    try {
      return Enum.valueOf(type, value.trim().toUpperCase());
    } catch (IllegalArgumentException e) {
      throw new CustomException(error);
    }
  }

  private MemberMeResponse toMeResponse(Member member, MemberProfile profile) {
    LocalDateTime now = LocalDateTime.now();
    List<String> roles =
        roleAssignmentRepository.findActiveByMember(member.getId(), now).stream()
            .map(a -> a.getRole().getCode())
            .distinct()
            .toList();
    List<Permission> permissions =
        member.getStatus() == MemberStatus.ACTIVE
            ? roleAssignmentRepository.findActiveGlobalPermissions(member.getId(), now).stream()
                .sorted()
                .toList()
            : List.of();
    return MemberMeResponse.of(member, profile, roles, permissions);
  }
}
