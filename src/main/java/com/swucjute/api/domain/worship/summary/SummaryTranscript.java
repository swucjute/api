package com.swucjute.api.domain.worship.summary;

import java.time.Instant;
import java.util.*;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "worship_summary_transcripts")
public record SummaryTranscript(
    @Id String id,
    Long worshipId,
    String videoId,
    Transcript transcript,
    Integer startId,
    Integer endId,
    String selectedForJobId,
    Instant createdAt,
    SermonScope scope) {
  public List<Transcript.Cue> selectedCues() {
    return scope == null ? transcript.extract(startId, endId) : scope.selected(transcript);
  }

  public SummaryTranscript withScope(SermonScope scope) {
    if (scope != null) scope.validate(transcript);
    return new SummaryTranscript(
        id, worshipId, videoId, transcript, startId, endId, selectedForJobId, createdAt, scope);
  }

  public static SummaryTranscript create(
      Long worshipId, String videoId, Transcript transcript, Integer start, Integer end) {
    return create(worshipId, videoId, transcript, start, end, null);
  }

  public static SummaryTranscript create(
      Long worshipId,
      String videoId,
      Transcript transcript,
      Integer start,
      Integer end,
      String jobId) {
    return new SummaryTranscript(
        UUID.randomUUID().toString(),
        worshipId,
        videoId,
        transcript,
        start,
        end,
        jobId,
        Instant.now(),
        null);
  }
}
