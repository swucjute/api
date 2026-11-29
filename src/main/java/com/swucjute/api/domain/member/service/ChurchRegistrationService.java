package com.swucjute.api.domain.member.service;

import com.swucjute.api.domain.member.dto.request.ChurchRegistrationApproveRequest;
import com.swucjute.api.domain.member.dto.request.ChurchRegistrationCreateRequest;
import com.swucjute.api.domain.member.dto.response.ChurchMemberResponse;
import com.swucjute.api.domain.member.dto.response.ChurchRegistrationAdminResponse;
import com.swucjute.api.domain.member.dto.response.ChurchRegistrationResponse;
import com.swucjute.api.domain.member.entity.Cell;
import com.swucjute.api.domain.member.entity.ChurchMember;
import com.swucjute.api.domain.member.entity.ChurchRegistrationRequest;
import com.swucjute.api.domain.member.entity.ChurchRegistrationStatus;
import com.swucjute.api.domain.member.entity.Member;
import com.swucjute.api.domain.member.repository.CellRepository;
import com.swucjute.api.domain.member.repository.ChurchMemberRepository;
import com.swucjute.api.domain.member.repository.ChurchRegistrationRequestRepository;
import com.swucjute.api.domain.member.repository.MemberProfileRepository;
import com.swucjute.api.domain.member.repository.MemberRepository;
import com.swucjute.api.global.common.PageResponse;
import com.swucjute.api.global.exception.CustomException;
import com.swucjute.api.global.exception.ErrorCode;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 교적 등록 요청. 교적에 없는 청년이 등록을 요청하고 교적 담당자(CHURCH_REGISTRATION_REVIEW)가 승인·거절한다.
 *
 * <p>정책(D03 변경안): 교적과 일치하면 본인 확인으로 보고 자동 승인(ACTIVE)한다. 이 요청은 교적에 없는 사람만 거친다. 승인되어도 회원은 아직
 * PENDING이며, 이어서 프로필을 등록하면 승인된 교적에 연결되고 ACTIVE가 된다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ChurchRegistrationService {

  private final ChurchRegistrationRequestRepository requestRepository;
  private final ChurchMemberRepository churchMemberRepository;
  private final MemberProfileRepository memberProfileRepository;
  private final MemberRepository memberRepository;
  private final CellRepository cellRepository;

  /** 교적 등록 요청. 이미 교적이 있거나 대기 중인 요청이 있으면 거절한다. */
  @Transactional
  public ChurchRegistrationResponse request(Long memberId, ChurchRegistrationCreateRequest req) {
    Member member = findMember(memberId);
    if (memberProfileRepository
        .findByMember(member)
        .map(profile -> profile.getChurchMember() != null)
        .orElse(false)) {
      throw new CustomException(ErrorCode.CHURCH_MEMBER_ALREADY_LINKED);
    }
    // 완전 일치 교적이 있으면 요청 대신 프로필 등록으로 안내한다. 일부만 일치(번호 변경 등)하면 요청을 받고 담당자가 후보를 보고 판단한다.
    if (!churchMemberRepository
        .findExactMatches(req.name().trim(), req.birthDate(), req.phoneNumber())
        .isEmpty()) {
      throw new CustomException(ErrorCode.CHURCH_MEMBER_ALREADY_EXISTS);
    }
    if (requestRepository.existsByPendingMemberId(memberId)) {
      throw new CustomException(ErrorCode.CHURCH_REGISTRATION_ALREADY_PENDING);
    }
    try {
      ChurchRegistrationRequest saved =
          requestRepository.saveAndFlush(
              ChurchRegistrationRequest.create(
                  member, req.name().trim(), req.gender(), req.birthDate(), req.phoneNumber()));
      return ChurchRegistrationResponse.of(saved);
    } catch (DataIntegrityViolationException e) {
      // 동시에 두 번 요청한 경우: pending_member_id UNIQUE 제약이 두 번째 요청을 막는다
      throw new CustomException(ErrorCode.CHURCH_REGISTRATION_ALREADY_PENDING);
    }
  }

  /** 내 가장 최근 요청 (대기 화면 상태 표시용). */
  public ChurchRegistrationResponse getMyLatest(Long memberId) {
    return requestRepository
        .findFirstByMemberIdOrderByIdDesc(memberId)
        .map(ChurchRegistrationResponse::of)
        .orElseThrow(() -> new CustomException(ErrorCode.CHURCH_REGISTRATION_NOT_FOUND));
  }

  /** 본인의 대기 중 요청 취소. */
  @Transactional
  public Void cancel(Long memberId, Long requestId) {
    ChurchRegistrationRequest r = lockPending(requestId);
    if (!r.getMember().getId().equals(memberId)) {
      throw new CustomException(ErrorCode.CHURCH_REGISTRATION_NOT_FOUND);
    }
    r.cancel(LocalDateTime.now());
    return null;
  }

  /** 교적 담당자: 상태별 요청 목록(기본 PENDING), 비슷한 기존 교적 후보 포함. */
  public PageResponse<ChurchRegistrationAdminResponse> list(
      ChurchRegistrationStatus status, int page, int size) {
    var requests =
        requestRepository.findByStatus(
            status == null ? ChurchRegistrationStatus.PENDING : status,
            PageRequest.of(page, size, Sort.by(Sort.Direction.ASC, "id")));
    return PageResponse.of(
        requests.map(
            r ->
                ChurchRegistrationAdminResponse.of(
                    r,
                    r.isPending()
                        ? findCandidates(r.getName(), r.getBirthDate(), r.getPhoneNumber())
                        : List.of())));
  }

  /** 교적 담당자: 승인. 기존 교적에 연결하거나 새 교적을 만든다. */
  @Transactional
  public ChurchRegistrationAdminResponse approve(
      Long reviewerId, Long requestId, ChurchRegistrationApproveRequest req) {
    ChurchRegistrationRequest r = lockPending(requestId);
    ChurchMember churchMember;
    if (req != null && req.linkChurchMemberId() != null) {
      churchMember =
          churchMemberRepository
              .findById(req.linkChurchMemberId())
              .orElseThrow(() -> new CustomException(ErrorCode.CHURCH_MEMBER_NOT_FOUND));
      if (memberProfileRepository.findByChurchMember(churchMember).isPresent()) {
        throw new CustomException(ErrorCode.CHURCH_MEMBER_ALREADY_LINKED);
      }
      churchMember.assignGenderIfAbsent(r.getGender());
    } else {
      Cell cell =
          req == null || req.cellId() == null
              ? null
              : cellRepository
                  .findById(req.cellId())
                  .orElseThrow(() -> new CustomException(ErrorCode.CELL_NOT_FOUND));
      churchMember =
          churchMemberRepository.save(
              ChurchMember.create(
                  r.getName(), r.getGender(), r.getBirthDate(), r.getPhoneNumber(), cell));
    }
    r.approve(churchMember, findMember(reviewerId), LocalDateTime.now());
    return ChurchRegistrationAdminResponse.of(r, List.of());
  }

  /** 교적 담당자: 거절. 요청자는 다시 요청할 수 있다. */
  @Transactional
  public ChurchRegistrationAdminResponse reject(Long reviewerId, Long requestId, String reason) {
    ChurchRegistrationRequest r = lockPending(requestId);
    r.reject(reason.trim(), findMember(reviewerId), LocalDateTime.now());
    return ChurchRegistrationAdminResponse.of(r, List.of());
  }

  private ChurchRegistrationRequest lockPending(Long requestId) {
    ChurchRegistrationRequest r =
        requestRepository
            .lockById(requestId)
            .orElseThrow(() -> new CustomException(ErrorCode.CHURCH_REGISTRATION_NOT_FOUND));
    if (!r.isPending()) {
      throw new CustomException(ErrorCode.CHURCH_REGISTRATION_NOT_PENDING);
    }
    return r;
  }

  private List<ChurchMemberResponse> findCandidates(
      String name, java.time.LocalDate birthDate, String phoneNumber) {
    return churchMemberRepository.findCandidates(name.trim(), birthDate, phoneNumber).stream()
        .map(ChurchMemberResponse::of)
        .toList();
  }

  private Member findMember(Long memberId) {
    return memberRepository
        .findById(memberId)
        .filter(m -> !m.isWithdrawn())
        .orElseThrow(() -> new CustomException(ErrorCode.MEMBER_NOT_FOUND));
  }
}
