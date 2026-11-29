package com.swucjute.api.domain.worship.summary;

import java.util.List;

public interface SummaryAi {
  record Selection(int startId, int endId, long inputTokens, long outputTokens, SermonScope scope) {
    public Selection(int startId, int endId, long inputTokens, long outputTokens) {
      this(
          startId,
          endId,
          inputTokens,
          outputTokens,
          new SermonScope(startId, endId, startId, endId, null, null, null, null));
    }
  }

  record Result(String text, long inputTokens, long outputTokens, WeeklyContent content) {
    public Result(String text, long inputTokens, long outputTokens) {
      this(text, inputTokens, outputTokens, null);
    }
  }

  default Result compose(SummaryTranscript transcript, String model) {
    return summarize(transcript.selectedCues(), transcript.transcript().metadata(), model);
  }

  Selection select(Transcript transcript, String model);

  Result summarize(List<Transcript.Cue> sermon, SermonMetadata metadata, String model);

  default Result summarize(List<Transcript.Cue> sermon, String model) {
    return summarize(sermon, null, model);
  }
}
