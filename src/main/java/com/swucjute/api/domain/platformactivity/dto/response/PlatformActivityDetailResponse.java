package com.swucjute.api.domain.platformactivity.dto.response;

import java.time.LocalDateTime;
import java.util.List;

public record PlatformActivityDetailResponse(
    Long id,
    Long platformId,
    String platformTitle,
    String imageUrl,
    String content,
    String writer,
    LocalDateTime createdAt,
    int likeCount,
    int commentCount,
    boolean likedByMe,
    List<PlatformActivityCommentResponse> comments) {}
