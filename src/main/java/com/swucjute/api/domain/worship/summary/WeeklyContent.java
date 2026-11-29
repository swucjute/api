package com.swucjute.api.domain.worship.summary;

import java.util.*;

public record WeeklyContent(
    List<String> appParagraphs,
    List<String> summaryLines,
    List<Prayer> prayers,
    String prayerRefrain,
    List<Integer> refrainSourceIds,
    List<Card> keywords,
    Integer featuredQuoteIndex,
    List<String> questions,
    String closing,
    String coverIcon,
    String seriesTitle,
    Integer seriesPart,
    List<Integer> seriesSourceIds) {
  public record Prayer(String text, List<Integer> sourceIds) {}

  public record Card(
      String title,
      List<String> points,
      String quote,
      List<Integer> sourceIds,
      String keyword,
      String icon) {}

  public static final Set<String> ICONS =
      Set.of("wheat", "sheep", "donkey", "wood", "seed", "lamp", "none");

  public String appSummary() {
    return String.join("\n\n", appParagraphs);
  }

  public String proseSummary() {
    return String.join(" ", summaryLines);
  }

  /** Quotes are copied by the server from selected original cue IDs, never authored by AI. */
  public WeeklyContent groundQuotes(SummaryTranscript doc) {
    if (keywords == null || doc.scope() == null) fail("AI_INVALID_CARDS");
    var grounded = new ArrayList<Card>();
    boolean illustrationUsed = false;
    for (var c : keywords) {
      if (c == null) fail("AI_INVALID_EVIDENCE");
      var choice =
          QuoteChoices.from(doc).stream()
              .filter(q -> q.key().equals(c.quote()))
              .findFirst()
              .orElseThrow(() -> new PipelineFailure("AI_INVALID_QUOTE_CHOICE", false));
      var ids = choice.sourceIds();
      String quote = choice.text();
      String icon = illustrationUsed ? "none" : c.icon();
      if (!"none".equals(icon)) illustrationUsed = true;
      grounded.add(new Card(c.title(), c.points(), quote, ids, c.keyword(), icon));
    }
    return new WeeklyContent(
        appParagraphs,
        summaryLines,
        prayers,
        prayerRefrain,
        refrainSourceIds,
        grounded,
        featuredQuoteIndex,
        questions,
        closing,
        coverIcon,
        seriesTitle,
        seriesPart,
        seriesSourceIds);
  }

  public void validate(SummaryTranscript doc) {
    var scope = doc.scope();
    if (scope == null || scope.prayerStartId() == null) fail("PRAYER_NOT_FOUND");
    var sermon = scope.sermon(doc.transcript());
    var prayer = scope.prayer(doc.transcript());
    strings(appParagraphs, 3, 3, 60);
    if (!appParagraphs.get(0).startsWith("이번 설교는 ") || !appParagraphs.get(2).startsWith("핵심 메시지:"))
      fail("AI_INVALID_SUMMARY");
    strings(summaryLines, 3, 3, 45);
    if (prayers == null || prayers.size() < 3 || prayers.size() > 4) fail("AI_INVALID_PRAYER");
    for (var p : prayers) {
      text(p.text(), 40);
      if (!p.text().replaceAll("[.!。]+$", "").endsWith("하소서")) fail("AI_INVALID_PRAYER");
      evidence(p.sourceIds(), prayer);
    }
    if (prayerRefrain == null || refrainSourceIds == null) fail("AI_INVALID_PRAYER");
    if (!prayerRefrain.isBlank()) {
      text(prayerRefrain, 40);
      if (!normalize(evidence(refrainSourceIds, prayer)).contains(normalize(prayerRefrain)))
        fail("AI_UNSUPPORTED_QUOTE");
    }
    if (keywords == null || keywords.size() != 3) fail("AI_INVALID_CARDS");
    for (var card : keywords) {
      text(card.title(), 45);
      strings(card.points(), 1, 3, 65);
      text(card.quote(), 80);
      text(card.keyword(), 35);
      if (!ICONS.contains(card.icon())) fail("AI_INVALID_CARDS");
      if (!normalize(evidence(card.sourceIds(), sermon)).contains(normalize(card.quote())))
        fail("AI_UNSUPPORTED_QUOTE");
      if (length(card.title() + String.join("", card.points()) + card.quote()) > 200)
        fail("AI_INVALID_CARDS");
    }
    // Null is accepted for content generated before the featured quote field was introduced.
    if (featuredQuoteIndex != null) {
      if (featuredQuoteIndex < 0 || featuredQuoteIndex >= keywords.size()) fail("AI_INVALID_CARDS");
      if (length(keywords.get(featuredQuoteIndex).quote()) > 55) fail("AI_INVALID_CARDS");
    }
    strings(questions, 3, 3, 45);
    text(closing, 45);
    if (!ICONS.contains(coverIcon)) fail("AI_INVALID_CARDS");
    if (length(doc.transcript().metadata().sermonTitle() + String.join("", summaryLines)) > 200
        || length(
                "함께 기도할 내용"
                    + String.join("", prayers.stream().map(Prayer::text).toList())
                    + prayerRefrain)
            > 200) fail("AI_INVALID_CARDS");
    if (seriesTitle == null || seriesSourceIds == null) fail("AI_INVALID_CARDS");
    if (!seriesTitle.isBlank()) {
      text(seriesTitle, 40);
      if (seriesPart == null || seriesPart < 1 || seriesPart > 99 || seriesSourceIds.isEmpty())
        fail("AI_INVALID_CARDS");
      if (!normalize(evidence(seriesSourceIds, sermon)).contains(normalize(seriesTitle)))
        fail("AI_UNSUPPORTED_QUOTE");
    } else if (seriesPart != null) fail("AI_INVALID_CARDS");
    String output = appSummary() + proseSummary() + prayers + keywords + questions + closing;
    if (java.util.regex.Pattern.compile(
            "\\d[\\d,]*\\s*(?:천|만|억)?\\s*원|\\b01[016789][- ]?\\d{3,4}[- ]?\\d{4}\\b")
        .matcher(output)
        .find()) fail("AI_PRIVATE_DETAIL");
  }

  public int resolvedFeaturedQuoteIndex() {
    return featuredQuoteIndex == null ? 2 : featuredQuoteIndex;
  }

  static String evidence(List<Integer> ids, List<Transcript.Cue> allowed) {
    if (ids == null || ids.isEmpty() || ids.size() > 30 || new HashSet<>(ids).size() != ids.size())
      fail("AI_INVALID_EVIDENCE");
    var set = new HashSet<>(ids);
    var cues = allowed.stream().filter(c -> set.contains(c.id())).toList();
    if (cues.size() != ids.size()) fail("AI_INVALID_EVIDENCE");
    return Transcript.text(cues);
  }

  private static String normalize(String text) {
    return text.replaceAll("[\\s\\p{P}]+", "");
  }

  private static void strings(List<String> values, int min, int max, int length) {
    if (values == null || values.size() < min || values.size() > max) fail("AI_INVALID_CONTENT");
    values.forEach(s -> text(s, length));
  }

  private static void text(String value, int max) {
    if (value == null || value.isBlank() || length(value) > max || value.contains("\n"))
      fail("AI_INVALID_CONTENT");
  }

  private static int length(String s) {
    return s.codePointCount(0, s.length());
  }

  private static void fail(String code) {
    throw new PipelineFailure(code, false);
  }
}
