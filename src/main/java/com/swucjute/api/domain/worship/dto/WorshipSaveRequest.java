package com.swucjute.api.domain.worship.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import java.util.List;

public record WorshipSaveRequest(
    @NotBlank(message = "sermonTitle는 필수입니다")
        @Size(max = 150, message = "sermonTitle는 150자 이하여야 합니다")
        String sermonTitle,
    @NotNull(message = "worshipAt은 필수입니다") LocalDateTime worshipAt,
    @Size(max = 50, message = "preacherName는 50자 이하여야 합니다") String preacherName,
    @Size(max = 100, message = "verseReference는 100자 이하여야 합니다") String verseReference,
    @Size(max = 50000, message = "verseText는 50000자 이하여야 합니다") String verseText,
    @Size(max = 500, message = "youtubeUrl은 500자 이하여야 합니다") String youtubeUrl,
    String status,
    @Valid @Size(max = 100, message = "bulletins는 100개 이하여야 합니다")
        List<WorshipBulletinRequest> bulletins,
    @Valid @Size(max = 100, message = "praises는 100개 이하여야 합니다") List<WorshipPraiseRequest> praises,
    @Valid @Size(max = 100, message = "announcements는 100개 이하여야 합니다")
        List<WorshipAnnouncementRequest> announcements) {

  public record WorshipBulletinRequest(
      @Min(value = 1, message = "sortOrder는 1 이상이어야 합니다")
          @Max(value = 32767, message = "sortOrder는 32767 이하여야 합니다")
          Integer sortOrder,
      @NotBlank(message = "imageUrl은 필수입니다") @Size(max = 500, message = "imageUrl은 500자 이하여야 합니다")
          String imageUrl,
      @NotBlank(message = "mimeType는 필수입니다") @Size(max = 50, message = "mimeType는 50자 이하여야 합니다")
          String mimeType,
      @Size(max = 200, message = "fileName는 200자 이하여야 합니다") String fileName) {}

  public record WorshipPraiseRequest(
      @Min(value = 1, message = "sortOrder는 1 이상이어야 합니다")
          @Max(value = 32767, message = "sortOrder는 32767 이하여야 합니다")
          Integer sortOrder,
      @NotBlank(message = "title는 필수입니다") @Size(max = 200, message = "title는 200자 이하여야 합니다")
          String title,
      @Size(max = 200, message = "artist는 200자 이하여야 합니다") String artist,
      @Pattern(regexp = "[A-Za-z0-9_-]{11}", message = "youtubeVideoId 형식이 올바르지 않습니다")
          String youtubeVideoId) {}

  public record WorshipAnnouncementRequest(
      @Min(value = 1, message = "sortOrder는 1 이상이어야 합니다")
          @Max(value = 32767, message = "sortOrder는 32767 이하여야 합니다")
          Integer sortOrder,
      @NotBlank(message = "title는 필수입니다") @Size(max = 200, message = "title는 200자 이하여야 합니다")
          String title,
      @Size(max = 50000, message = "content는 50000자 이하여야 합니다") String content,
      @Size(max = 500, message = "linkUrl은 500자 이하여야 합니다") String linkUrl,
      @Size(max = 100, message = "linkLabel은 100자 이하여야 합니다") String linkLabel,
      Boolean afterServiceEvent) {}
}
