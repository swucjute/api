package com.swucjute.api.domain.worship.summary;

import java.util.*;
import java.util.regex.*;

public record Transcript(String trackId, String source, List<Cue> cues, SermonMetadata metadata) {
  public Transcript(String trackId, String source, List<Cue> cues) {
    this(trackId, source, cues, null);
  }

  public Transcript withMetadata(SermonMetadata metadata) {
    return new Transcript(trackId, source, cues, metadata);
  }

  public record Cue(int id, long startMs, long endMs, String text) {}

  private static final Pattern TIMING =
      Pattern.compile(
          "(\\d{2,}):(\\d{2}):(\\d{2})[,.](\\d{3})\\s+-->\\s+(\\d{2,}):(\\d{2}):(\\d{2})[,.](\\d{3}).*");

  public static Transcript parseSrt(String trackId, String source, String raw) {
    if (raw != null && raw.isBlank()) throw new PipelineFailure("CAPTION_NOT_FOUND", true);
    if (raw == null) throw new PipelineFailure("INVALID_CAPTION", false);
    List<Cue> cues = new ArrayList<>();
    for (String block : raw.replace("\r", "").replace("\ufeff", "").strip().split("\n\\s*\n")) {
      String[] lines = block.split("\n");
      int timing = lines.length > 0 && lines[0].contains("-->") ? 0 : 1;
      if (lines.length <= timing + 1) throw new PipelineFailure("INVALID_CAPTION", false);
      Matcher m = TIMING.matcher(lines[timing].strip());
      if (!m.matches()) throw new PipelineFailure("INVALID_CAPTION", false);
      long start = millis(m, 1), end = millis(m, 5);
      String text = String.join("\n", Arrays.copyOfRange(lines, timing + 1, lines.length)).strip();
      if (text.isBlank()
          || end <= start
          || (!cues.isEmpty() && start < cues.get(cues.size() - 1).startMs()))
        throw new PipelineFailure("INVALID_CAPTION", false);
      cues.add(new Cue(cues.size() + 1, start, end, text));
    }
    if (cues.isEmpty()) throw new PipelineFailure("CAPTION_NOT_FOUND", true);
    return new Transcript(trackId, source, List.copyOf(cues));
  }

  private static long millis(Matcher m, int i) {
    long h = Long.parseLong(m.group(i)),
        min = Long.parseLong(m.group(i + 1)),
        sec = Long.parseLong(m.group(i + 2));
    if (min > 59 || sec > 59 || h > 1000) throw new PipelineFailure("INVALID_CAPTION", false);
    return ((h * 60 + min) * 60 + sec) * 1000 + Long.parseLong(m.group(i + 3));
  }

  public List<Cue> extract(int startId, int endId) {
    if (startId < 1 || endId < startId || endId > cues.size())
      throw new PipelineFailure("INVALID_SERMON_RANGE", false);
    return List.copyOf(cues.subList(startId - 1, endId));
  }

  public List<Cue> extractTime(long startMs, long endMs) {
    if (startMs < 0 || endMs <= startMs || endMs > cues.get(cues.size() - 1).endMs())
      throw new PipelineFailure("INVALID_SERMON_RANGE", false);
    var result = cues.stream().filter(c -> c.endMs() > startMs && c.startMs() < endMs).toList();
    if (result.isEmpty()) throw new PipelineFailure("INVALID_SERMON_RANGE", false);
    return result;
  }

  public static boolean markerOnly(String text) {
    return text.replaceAll("\\[[^\\]]*\\]", "").isBlank();
  }

  public static String srt(List<Cue> cues) {
    var result = new StringBuilder();
    int number = 1;
    for (var cue : cues) {
      if (markerOnly(cue.text())) continue;
      result
          .append(number++)
          .append("\n")
          .append(timestamp(cue.startMs()))
          .append(" --> ")
          .append(timestamp(cue.endMs()))
          .append("\n")
          .append(cue.text())
          .append("\n\n");
    }
    return result.toString();
  }

  private static String timestamp(long ms) {
    return String.format(
        java.util.Locale.ROOT,
        "%02d:%02d:%02d,%03d",
        ms / 3600000,
        (ms / 60000) % 60,
        (ms / 1000) % 60,
        ms % 1000);
  }

  public static String text(List<Cue> cues) {
    return String.join("\n", cues.stream().map(Cue::text).toList());
  }
}
