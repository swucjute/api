package com.swucjute.api.domain.member.entity;

/** 교적 등록 요청 상태. PENDING에서만 승인·거절·취소할 수 있다. */
public enum ChurchRegistrationStatus {
  PENDING,
  APPROVED,
  REJECTED,
  CANCELLED
}
