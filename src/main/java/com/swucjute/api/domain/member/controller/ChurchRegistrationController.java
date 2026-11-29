package com.swucjute.api.domain.member.controller;

import com.swucjute.api.domain.member.dto.request.ChurchRegistrationCreateRequest;
import com.swucjute.api.domain.member.dto.response.ChurchRegistrationResponse;
import com.swucjute.api.domain.member.service.ChurchRegistrationService;
import com.swucjute.api.global.common.ApiPaths;
import com.swucjute.api.global.common.ApiResponse;
import com.swucjute.api.global.security.MemberPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 본인 교적 등록 요청. 승인 대기(PENDING) 회원도 사용할 수 있다(SecurityConfig). */
@Tag(name = "Church Registration", description = "교적 등록 요청 API")
@RestController
@RequiredArgsConstructor
@RequestMapping(ApiPaths.MY_CHURCH_REGISTRATIONS)
public class ChurchRegistrationController {

  private final ChurchRegistrationService churchRegistrationService;

  @Operation(summary = "교적 등록 요청", description = "청년부 등록 조회에서 교적을 찾지 못했을 때, 조회 입력값과 성별로 등록을 요청한다.")
  @PostMapping
  public ApiResponse<ChurchRegistrationResponse> requestChurchRegistration(
      @AuthenticationPrincipal MemberPrincipal principal,
      @Valid @RequestBody ChurchRegistrationCreateRequest request) {
    return ApiResponse.success(churchRegistrationService.request(principal.memberId(), request));
  }

  @Operation(summary = "내 최근 교적 등록 요청 조회")
  @GetMapping("/latest")
  public ApiResponse<ChurchRegistrationResponse> getMyLatestChurchRegistration(
      @AuthenticationPrincipal MemberPrincipal principal) {
    return ApiResponse.success(churchRegistrationService.getMyLatest(principal.memberId()));
  }

  @Operation(summary = "교적 등록 요청 취소 (대기 중일 때만)")
  @DeleteMapping("/{requestId}")
  public ApiResponse<Void> cancelChurchRegistration(
      @AuthenticationPrincipal MemberPrincipal principal, @PathVariable Long requestId) {
    return ApiResponse.success(churchRegistrationService.cancel(principal.memberId(), requestId));
  }
}
