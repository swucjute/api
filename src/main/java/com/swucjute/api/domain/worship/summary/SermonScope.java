package com.swucjute.api.domain.worship.summary;

import java.util.*;

/** Original cue IDs; an optional intro-song gap is excluded without rewriting any text. */
public record SermonScope(
    int startId,
    int endId,
    int sermonStartId,
    int sermonEndId,
    Integer gapStartId,
    Integer gapEndId,
    Integer prayerStartId,
    Integer prayerEndId) {
  public void validate(Transcript transcript) {
    transcript.extract(startId, endId);
    transcript.extract(sermonStartId, sermonEndId);
    if (sermonStartId < startId || sermonEndId > endId) invalid();
    if ((gapStartId == null) != (gapEndId == null)) invalid();
    if (gapStartId != null) {
      transcript.extract(gapStartId, gapEndId);
      if (gapStartId <= startId || gapEndId >= sermonStartId) invalid();
    }
    if ((prayerStartId == null) != (prayerEndId == null)) invalid();
    if (prayerStartId != null) {
      transcript.extract(prayerStartId, prayerEndId);
      if (prayerStartId <= sermonEndId || prayerEndId > endId) invalid();
    }
  }

  public List<Transcript.Cue> selected(Transcript transcript) {
    validate(transcript);
    return transcript.extract(startId, endId).stream()
        .filter(c -> gapStartId == null || c.id() < gapStartId || c.id() > gapEndId)
        .filter(c -> !Transcript.markerOnly(c.text()))
        .toList();
  }

  public List<Transcript.Cue> sermon(Transcript transcript) {
    validate(transcript);
    return transcript.extract(sermonStartId, sermonEndId);
  }

  public List<Transcript.Cue> prayer(Transcript transcript) {
    validate(transcript);
    return prayerStartId == null ? List.of() : transcript.extract(prayerStartId, prayerEndId);
  }

  private static void invalid() {
    throw new PipelineFailure("INVALID_SERMON_RANGE", false);
  }
}
