package com.swucjute.api.domain.worship.summary;

import com.swucjute.api.global.common.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admin/worships/discovery")
@PreAuthorize("@worshipAccess.canManage(authentication)")
@RequiredArgsConstructor
public class YoutubeDiscoveryController {
  private final YoutubeDiscoveryService service;

  @GetMapping
  public ApiResponse<YoutubeDiscoveryStatusResponse> status(
      @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
    return ApiResponse.success(service.status(page, size));
  }

  @PostMapping
  @ResponseStatus(HttpStatus.ACCEPTED)
  public ApiResponse<YoutubeDiscoveryRequestResponse> request() {
    return ApiResponse.accepted(service.request(null));
  }

  @PostMapping("/{videoId}/retry")
  @ResponseStatus(HttpStatus.ACCEPTED)
  public ApiResponse<YoutubeDiscoveryRequestResponse> retry(@PathVariable String videoId) {
    return ApiResponse.accepted(service.request(videoId));
  }
}
