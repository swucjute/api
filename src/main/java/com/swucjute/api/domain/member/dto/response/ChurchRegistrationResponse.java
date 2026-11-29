package com.swucjute.api.domain.member.dto.response;

import com.swucjute.api.domain.member.entity.ChurchRegistrationRequest;
import com.swucjute.api.domain.member.entity.ChurchRegistrationStatus;
import com.swucjute.api.domain.member.entity.Gender;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** 교적 등록 요청 (본인 조회용). */
public record ChurchRegistrationResponse(
    Long requestId,
    String name,
    Gender gender,
    LocalDate birthDate,
    String phoneNumber,
    ChurchRegistrationStatus status,
    String rejectReason,
    LocalDateTime requestedAt,
    LocalDateTime reviewedAt) {

  public static ChurchRegistrationResponse of(ChurchRegistrationRequest r) {
    return new ChurchRegistrationResponse(
        r.getId(),
        r.getName(),
        r.getGender(),
        r.getBirthDate(),
        r.getPhoneNumber(),
        r.getStatus(),
        r.getRejectReason(),
        r.getCreatedAt(),
        r.getReviewedAt());
  }
}
