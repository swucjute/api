package com.swucjute.api.domain.member.controller;

import com.swucjute.api.domain.member.dto.request.ChurchRegistrationApproveRequest;
import com.swucjute.api.domain.member.dto.request.ChurchRegistrationRejectRequest;
import com.swucjute.api.domain.member.dto.response.ChurchRegistrationAdminResponse;
import com.swucjute.api.domain.member.entity.ChurchRegistrationStatus;
import com.swucjute.api.domain.member.service.ChurchRegistrationService;
import com.swucjute.api.global.common.ApiPaths;
import com.swucjute.api.global.common.ApiResponse;
import com.swucjute.api.global.common.PageResponse;
import com.swucjute.api.global.security.MemberPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 교적 담당자용 교적 등록 요청 관리. 권한 1단계에서 CHURCH_REGISTRATION_REVIEW는 최고관리자에게 있다. */
@Tag(name = "Church Registration Admin", description = "교적 등록 요청 관리 API (교적 담당자)")
@RestController
@RequiredArgsConstructor
@RequestMapping(ApiPaths.ADMIN_CHURCH_REGISTRATIONS)
@PreAuthorize("@authz.can('CHURCH_REGISTRATION_REVIEW')")
public class ChurchRegistrationAdminController {

  private final ChurchRegistrationService churchRegistrationService;

  @Operation(summary = "교적 등록 요청 목록 (기본: 대기 중, 오래된 순)")
  @GetMapping
  public ApiResponse<PageResponse<ChurchRegistrationAdminResponse>> listChurchRegistrations(
      @RequestParam(required = false) ChurchRegistrationStatus status,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size) {
    return ApiResponse.success(churchRegistrationService.list(status, page, size));
  }

  @Operation(
      summary = "교적 등록 요청 승인",
      description = "linkChurchMemberId를 주면 기존 교적에 연결하고, 없으면 새 교적을 만든다(cellId로 셀 배정 가능).")
  @PostMapping("/{requestId}/approve")
  public ApiResponse<ChurchRegistrationAdminResponse> approveChurchRegistration(
      @AuthenticationPrincipal MemberPrincipal principal,
      @PathVariable Long requestId,
      @RequestBody(required = false) ChurchRegistrationApproveRequest request) {
    return ApiResponse.success(
        churchRegistrationService.approve(principal.memberId(), requestId, request));
  }

  @Operation(summary = "교적 등록 요청 거절")
  @PostMapping("/{requestId}/reject")
  public ApiResponse<ChurchRegistrationAdminResponse> rejectChurchRegistration(
      @AuthenticationPrincipal MemberPrincipal principal,
      @PathVariable Long requestId,
      @Valid @RequestBody ChurchRegistrationRejectRequest request) {
    return ApiResponse.success(
        churchRegistrationService.reject(principal.memberId(), requestId, request.reason()));
  }
}
