package com.swucjute.api.domain.worship.summary;

/** 탐색 실행 요청 접수 결과. 실제 탐색은 워커가 비동기로 수행한다. */
public record YoutubeDiscoveryRequestResponse(String status) {
  public static YoutubeDiscoveryRequestResponse queued() {
    return new YoutubeDiscoveryRequestResponse("QUEUED");
  }
}
