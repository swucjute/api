package com.swucjute.api.domain.member.dto.response;

/**
 * 청년부 등록 조회 결과. 교적부의 개인정보(전화번호·생년월일·성별 등)는 돌려주지 않는다 — 조회 입력값만으로 타인의 정보를 알아내는 것을 막기 위해서다. 사용자는 자신이
 * 입력한 값으로 프로필을 등록하고, 서버가 교적을 연결한다.
 */
public record ChurchLookupResponse(boolean matched) {}
