package com.swucjute.api.domain.worship.summary;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.LocalDate;

/**
 * 공개 설교 요약. 게시된 버전이 없으면 {@code status=UNAVAILABLE}이고 나머지 필드는 null이다. {@code content}·{@code
 * prayerTopics}는 AI가 만든 구조화 데이터(JSON)를 그대로 전달한다.
 */
public record PublicSummaryResponse(
    Long worshipId,
    String status,
    String versionId,
    String sermonSummary,
    String youtubeTitle,
    String sermonTitle,
    String verseReference,
    String preacherName,
    LocalDate worshipDate,
    String dateSource,
    JsonNode content,
    String cardnewsUrl,
    String cardnewsBulletUrl,
    String cardnewsProseUrl,
    String prayerSummary,
    JsonNode prayerTopics,
    Long startMs,
    Long endMs) {

  public static PublicSummaryResponse unavailable(Long worshipId) {
    return new PublicSummaryResponse(
        worshipId,
        "UNAVAILABLE",
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null);
  }
}
