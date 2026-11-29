package com.swucjute.api.domain.worship.summary;

import com.swucjute.api.global.common.PageResponse;
import java.time.Instant;

/** 유튜브 예배 영상 탐색 현황 (관리자용). */
public record YoutubeDiscoveryStatusResponse(
    boolean enabled,
    boolean autoPublish,
    boolean requested,
    boolean running,
    Instant nextRunAt,
    Instant lastStartedAt,
    Instant lastCompletedAt,
    String lastError,
    PageResponse<YoutubeDiscovery> videos) {}
