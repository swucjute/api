package com.swucjute.api.domain.member.dto.response;

import com.swucjute.api.domain.member.entity.ChurchRegistrationRequest;
import com.swucjute.api.domain.member.entity.ChurchRegistrationStatus;
import com.swucjute.api.domain.member.entity.Gender;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 교적 등록 요청 (교적 담당자용). {@code candidates}는 이름(포함)+생년월일/전화번호가 비슷한 기존 교적으로, 승인 시 새로 만들지 기존 교적에 연결할지
 * 판단하는 데 쓴다.
 */
public record ChurchRegistrationAdminResponse(
    Long requestId,
    Long memberId,
    String name,
    Gender gender,
    LocalDate birthDate,
    String phoneNumber,
    ChurchRegistrationStatus status,
    String rejectReason,
    Long churchMemberId,
    LocalDateTime requestedAt,
    LocalDateTime reviewedAt,
    List<ChurchMemberResponse> candidates) {

  public static ChurchRegistrationAdminResponse of(
      ChurchRegistrationRequest r, List<ChurchMemberResponse> candidates) {
    return new ChurchRegistrationAdminResponse(
        r.getId(),
        r.getMember().getId(),
        r.getName(),
        r.getGender(),
        r.getBirthDate(),
        r.getPhoneNumber(),
        r.getStatus(),
        r.getRejectReason(),
        r.getChurchMember() == null ? null : r.getChurchMember().getId(),
        r.getCreatedAt(),
        r.getReviewedAt(),
        candidates);
  }
}
