package com.swucjute.api.global.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.swucjute.api.domain.member.entity.MemberStatus;
import com.swucjute.api.global.common.ApiResponse;
import com.swucjute.api.global.exception.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

/** URL 단계(회원 상태 게이트)에서 거부된 요청에 403 JSON을 반환한다. 승인 대기 회원과 차단·비활성 회원을 구분해 프론트가 안내 화면을 고를 수 있게 한다. */
@Component
@RequiredArgsConstructor
public class MemberAccessDeniedHandler implements AccessDeniedHandler {

  private final ObjectMapper objectMapper;

  @Override
  public void handle(
      HttpServletRequest request,
      HttpServletResponse response,
      AccessDeniedException accessDeniedException)
      throws IOException {
    ErrorCode errorCode = ErrorCode.FORBIDDEN;
    var authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication != null && authentication.getPrincipal() instanceof MemberPrincipal p) {
      if (p.status() == MemberStatus.PENDING) {
        errorCode = ErrorCode.MEMBER_APPROVAL_REQUIRED;
      } else if (p.status() != MemberStatus.ACTIVE) {
        errorCode = ErrorCode.MEMBER_NOT_ACTIVE;
      }
    }
    response.setStatus(errorCode.getStatus());
    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
    response.setCharacterEncoding("UTF-8");
    objectMapper.writeValue(
        response.getWriter(), ApiResponse.error(errorCode.getStatus(), errorCode.getMessage()));
  }
}
