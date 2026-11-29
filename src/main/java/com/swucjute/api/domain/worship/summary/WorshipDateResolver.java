package com.swucjute.api.domain.worship.summary;

import java.time.*;
import java.util.*;
import java.util.regex.*;

public final class WorshipDateResolver {
  private WorshipDateResolver() {}

  private static final Pattern NEXT =
      Pattern.compile("다음\\s*주일\\s*(\\d{1,2})\\s*월\\s*(\\d{1,2})\\s*일");

  public static SermonMetadata resolve(Transcript transcript, LocalDate reference) {
    if (reference == null) throw new PipelineFailure("WORSHIP_DATE_REQUIRED", false);
    var matches = NEXT.matcher(Transcript.text(transcript.cues()));
    var dates = new LinkedHashMap<LocalDate, String>();
    while (matches.find()) {
      MonthDay monthDay;
      try {
        monthDay =
            MonthDay.of(Integer.parseInt(matches.group(1)), Integer.parseInt(matches.group(2)));
      } catch (DateTimeException e) {
        throw new PipelineFailure("WORSHIP_DATE_CONFLICT", false);
      }
      for (int year = reference.getYear() - 1; year <= reference.getYear() + 1; year++) {
        if (!monthDay.isValidYear(year)) continue;
        try {
          var next =
              LocalDate.of(
                  year, Integer.parseInt(matches.group(1)), Integer.parseInt(matches.group(2)));
          if (Math.abs(java.time.temporal.ChronoUnit.DAYS.between(reference, next)) > 14) continue;
          if (next.getDayOfWeek() != DayOfWeek.SUNDAY)
            throw new PipelineFailure("WORSHIP_DATE_CONFLICT", false);
          var date = next.minusWeeks(1);
          if (Math.abs(java.time.temporal.ChronoUnit.DAYS.between(reference, date)) > 2)
            throw new PipelineFailure("WORSHIP_DATE_CONFLICT", false);
          dates.put(date, matches.group());
        } catch (DateTimeException e) {
          throw new PipelineFailure("WORSHIP_DATE_CONFLICT", false);
        }
      }
    }
    if (dates.size() > 1) throw new PipelineFailure("WORSHIP_DATE_CONFLICT", false);
    if (dates.isEmpty())
      return transcript.metadata().withDate(reference, "VIDEO_OR_WORSHIP_DATE", null);
    var entry = dates.entrySet().iterator().next();
    return transcript
        .metadata()
        .withDate(entry.getKey(), "NEXT_SUNDAY_ANNOUNCEMENT", entry.getValue());
  }
}
