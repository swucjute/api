package com.swucjute.api.domain.member.dto.request;

/**
 * 교적 등록 승인. {@code linkChurchMemberId}를 주면 새로 만들지 않고 기존 교적에 연결한다(오타·중복 교적 방지). 없으면 요청 정보로 교적을 새로
 * 만들고, {@code cellId}가 있으면 셀을 배정한다.
 */
public record ChurchRegistrationApproveRequest(Long linkChurchMemberId, Long cellId) {}
