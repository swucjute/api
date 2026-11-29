package com.swucjute.api.domain.worship.summary;

import java.util.regex.Pattern;

/** Source labels come from YouTube, never from generated prose or automatic captions. */
public record SermonMetadata(
    String youtubeTitle,
    String sermonTitle,
    String verseReference,
    String preacherName,
    java.time.LocalDate worshipDate,
    String dateSource,
    String dateEvidence) {
  public SermonMetadata(
      String youtubeTitle, String sermonTitle, String verseReference, String preacherName) {
    this(youtubeTitle, sermonTitle, verseReference, preacherName, null, null, null);
  }

  public SermonMetadata withDate(java.time.LocalDate date, String source, String evidence) {
    return new SermonMetadata(
        youtubeTitle, sermonTitle, verseReference, preacherName, date, source, evidence);
  }

  private static final Pattern TITLE =
      Pattern.compile("^\\[[^\\]]+\\]\\s*[\"“](.+?)[\"”]\\s*\\(([^()]+)\\)\\s*[_＿]\\s*(.+)$");

  public static SermonMetadata fromYoutubeTitle(String title) {
    if (title == null || title.isBlank()) throw new PipelineFailure("VIDEO_TITLE_MISSING", false);
    var match = TITLE.matcher(title);
    if (!match.matches()) return new SermonMetadata(title, title, null, null);
    return new SermonMetadata(title, match.group(1), match.group(2), match.group(3));
  }

  public String render(String body) {
    StringBuilder result = new StringBuilder("# ").append(escape(sermonTitle)).append("\n\n");
    if (verseReference != null)
      result.append("**본문 | ").append(escape(verseReference)).append("**\n\n");
    if (preacherName != null) result.append("설교자 | ").append(escape(preacherName)).append("\n\n");
    return result.append(body).toString();
  }

  // Escape source text for Markdown display; stored/API metadata remains verbatim.
  private static String escape(String value) {
    return value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\\", "\\\\")
        .replace("*", "\\*")
        .replace("_", "\\_")
        .replace("[", "\\[")
        .replace("]", "\\]")
        .replace("`", "\\`")
        .replace("#", "\\#")
        .replace("~", "\\~")
        .replace("\n", " ")
        .replace("\r", " ");
  }
}
