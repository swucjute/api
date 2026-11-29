package com.swucjute.api.domain.worship.summary;

import java.time.Instant;
import java.util.UUID;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "worship_summary_cardnews")
public record SummaryCardnews(
    @Id String id,
    Long worshipId,
    String jobId,
    CardnewsRenderer.Pages pages,
    String extractedSrt,
    String filenameStem,
    Instant createdAt) {
  public static SummaryCardnews create(
      Long worshipId, String jobId, CardnewsRenderer.Pages pages, SummaryTranscript doc) {
    return new SummaryCardnews(
        UUID.randomUUID().toString(),
        worshipId,
        jobId,
        pages,
        Transcript.srt(doc.selectedCues()),
        ContentFilename.stem(doc.transcript().metadata())
            + "_"
            + doc.transcript()
                .metadata()
                .worshipDate()
                .format(java.time.format.DateTimeFormatter.BASIC_ISO_DATE),
        Instant.now());
  }

  public String html(String variant) {
    return switch (variant) {
      case "deck" -> pages.deck();
      case "bullet" -> pages.bullet();
      case "prose" -> pages.prose();
      default ->
          throw new com.swucjute.api.global.exception.CustomException(
              com.swucjute.api.global.exception.ErrorCode.INVALID_INPUT);
    };
  }
}
