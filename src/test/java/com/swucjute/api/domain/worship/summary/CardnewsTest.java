package com.swucjute.api.domain.worship.summary;

import static org.assertj.core.api.Assertions.*;

import java.time.LocalDate;
import java.util.*;
import org.junit.jupiter.api.Test;

class CardnewsTest {
  static SummaryTranscript document() {
    var texts =
        List.of(
            "오늘 하나님께서 주신 말씀은 마태복음 9장입니다.",
            "성경 봉독입니다.",
            "사랑의 주님이 날 사랑하시네.",
            "[음악] [노래]",
            "긍휼은 움직임입니다.",
            "주님의 마음을 품으세요.",
            "일꾼을 보내 달라고 기도하세요.",
            "응답 찬양입니다.",
            "[음악]",
            "주의 마음을 품게 하소서.",
            "일꾼을 보내게 하소서.",
            "서로 위로하게 하소서.",
            "예수님의 이름으로 기도드립니다. 아멘.",
            "준비된 예물을 드립니다.",
            "다음 주일 8월 30일은 특강입니다.");
    var cues = new ArrayList<Transcript.Cue>();
    for (int i = 0; i < texts.size(); i++)
      cues.add(new Transcript.Cue(i + 1, i * 3000L, i * 3000L + 4000, texts.get(i)));
    var t =
        new Transcript(
            "track",
            "AUTO_CAPTION",
            cues,
            SermonMetadata.fromYoutubeTitle("[주뜨청년부 주일예배] \"긍휼과 가능성\" (마 9:35-38)_김요한 목사님"));
    t = t.withMetadata(WorshipDateResolver.resolve(t, LocalDate.of(2026, 8, 23)));
    return SummaryTranscript.create(1L, "TPZAmCs3eFg", t, 1, 13, "job")
        .withScope(new SermonScope(1, 13, 5, 7, 3, 4, 10, 13));
  }

  static WeeklyContent content() {
    return new WeeklyContent(
        List.of("이번 설교는 긍휼을 중심으로, 사랑의 실천을 전합니다.", "주님의 마음을 품고 서로 위로하세요.", "핵심 메시지: 긍휼은 움직임입니다."),
        List.of("긍휼은 움직임입니다.", "주님의 마음을 품으세요.", "일꾼을 보내 달라고 기도하세요."),
        List.of(
            new WeeklyContent.Prayer("주의 마음을 품게 하소서.", List.of(10)),
            new WeeklyContent.Prayer("일꾼을 보내게 하소서", List.of(11)),
            new WeeklyContent.Prayer("서로 위로하게 하소서", List.of(12))),
        "",
        List.of(),
        List.of(
            new WeeklyContent.Card(
                "긍휼", List.of("긍휼은 움직임으로 나타납니다."), "긍휼은 움직임입니다.", List.of(5), "긍휼", "none"),
            new WeeklyContent.Card(
                "주님의 마음", List.of("주님의 마음을 품으세요."), "주님의 마음을 품으세요.", List.of(6), "마음", "sheep"),
            new WeeklyContent.Card(
                "일꾼", List.of("일꾼을 보내 달라고 기도하세요."), "일꾼을 보내 달라고 기도하세요.", List.of(7), "기도", "none")),
        2,
        List.of("나는 누구를 위로할까요?", "주님의 마음을 품고 있나요?", "일꾼을 위해 기도하고 있나요?"),
        "주님의 마음을 품으세요.",
        "wheat",
        "",
        null,
        List.of());
  }

  @Test
  void extractionPreservesTimestampsAndPostSermonSongButRemovesIntroAndMarkers() {
    var d = document();
    assertThat(d.selectedCues())
        .extracting(Transcript.Cue::id)
        .containsExactly(1, 2, 5, 6, 7, 8, 10, 11, 12, 13);
    var srt = Transcript.srt(d.selectedCues());
    assertThat(srt)
        .contains("3\n00:00:12,000 --> 00:00:16,000\n긍휼은 움직임입니다.", "응답 찬양입니다.")
        .doesNotContain("날 사랑하시네", "[음악]", "준비된 예물");
    assertThat(Transcript.parseSrt("x", "x", srt).cues()).hasSize(10);
    assertThatThrownBy(() -> d.withScope(new SermonScope(1, 13, 5, 7, 3, 5, 10, 13)))
        .isInstanceOf(PipelineFailure.class);
  }

  @Test
  void prayerEvidenceMustBeFromDecisionPrayerAndQuoteMustBeActualSermon() throws Exception {
    var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
    var c = content();
    c.validate(document());
    var tree = mapper.valueToTree(c);
    ((com.fasterxml.jackson.databind.node.ObjectNode) tree.path("prayers").get(0))
        .set("sourceIds", mapper.valueToTree(List.of(5)));
    var invalid = mapper.treeToValue(tree, WeeklyContent.class);
    assertThatThrownBy(() -> invalid.validate(document())).hasMessage("AI_INVALID_EVIDENCE");
    tree = mapper.valueToTree(c);
    ((com.fasterxml.jackson.databind.node.ObjectNode) tree.path("keywords").get(0))
        .put("quote", "설교자가 말하지 않은 인용");
    var invented = mapper.treeToValue(tree, WeeklyContent.class);
    assertThatThrownBy(() -> invented.validate(document())).hasMessage("AI_UNSUPPORTED_QUOTE");
  }

  @Test
  void serverCopiesQuotesInsteadOfTrustingGeneratedQuoteText() throws Exception {
    var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
    var tree = mapper.valueToTree(content());
    var choices = QuoteChoices.from(document());
    for (int i = 0; i < 3; i++)
      ((com.fasterxml.jackson.databind.node.ObjectNode) tree.path("keywords").get(i))
          .put("quote", choices.get(i).key());
    var grounded = mapper.treeToValue(tree, WeeklyContent.class).groundQuotes(document());
    grounded.validate(document());
    assertThat(grounded.keywords().get(0).quote()).isEqualTo("긍휼은 움직임입니다.");
  }

  @Test
  void datesUseNextSundayAnnouncementAndRejectConflict() {
    assertThat(document().transcript().metadata().worshipDate())
        .isEqualTo(LocalDate.of(2026, 8, 23));
    assertThat(document().transcript().metadata().dateSource())
        .isEqualTo("NEXT_SUNDAY_ANNOUNCEMENT");
    assertThatThrownBy(
            () -> WorshipDateResolver.resolve(document().transcript(), LocalDate.of(2026, 8, 30)))
        .hasMessage("WORSHIP_DATE_CONFLICT");
    var d = document();
    var t =
        new Transcript(
            "x",
            "x",
            List.of(new Transcript.Cue(1, 0, 1000, "다음 주일 1월 3일")),
            d.transcript().metadata());
    assertThat(WorshipDateResolver.resolve(t, LocalDate.of(2026, 12, 27)).worshipDate())
        .isEqualTo(LocalDate.of(2026, 12, 27));
  }

  @Test
  void fixedTemplateEscapesContentAndCreatesSixPlusTwoCovers() {
    var renderer = new CardnewsRenderer();
    var d = document();
    var m =
        new SermonMetadata(
            "raw",
            "<script>alert(1)</script>",
            "마 9:35-38",
            "목사",
            LocalDate.of(2026, 8, 23),
            "TEST",
            null);
    var pages = renderer.render(content(), m);
    assertThat(pages.deck().split("<section", -1)).hasSize(7);
    assertThat(pages.bullet().split("<section", -1)).hasSize(2);
    assertThat(pages.prose()).contains(content().proseSummary());
    assertThat(pages.deck())
        .contains("&lt;script&gt;alert(1)&lt;/script&gt;")
        .contains(
            "class='card prayer-card'",
            "class='card keyword-card keyword-card-3 featured-card'",
            "class='card application-card'")
        .doesNotContain("<script>alert(1)", "설교 후 결단 기도에서", "설교를 바탕으로 한 묵상 질문")
        .contains("<p class='quote featured-quote'>“일꾼을 보내 달라고 기도하세요.”</p>")
        .doesNotContain(
            "<p class='quote featured-quote'>“긍휼은 움직임입니다.”</p>",
            "<p class='quote featured-quote'>“주님의 마음을 품으세요.”</p>");
    assertThat(pages.deck().split("<p class='quote featured-quote'>", -1)).hasSize(2);
    assertThat(renderer.contentSecurityPolicy())
        .contains("script-src 'sha256-", "sandbox allow-scripts");
    assertThat(SummaryCardnews.create(1L, "job", pages, d).filenameStem())
        .isEqualTo("matthew9_20260823");
  }

  @Test
  void contentCreatedBeforeFeaturedQuoteFieldUsesLastKeywordCard() throws Exception {
    var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
    var tree = (com.fasterxml.jackson.databind.node.ObjectNode) mapper.valueToTree(content());
    tree.remove("featuredQuoteIndex");
    var legacy = mapper.treeToValue(tree, WeeklyContent.class);

    assertThat(legacy.featuredQuoteIndex()).isNull();
    assertThat(new CardnewsRenderer().render(legacy, document().transcript().metadata()).deck())
        .contains("<p class='quote featured-quote'>“일꾼을 보내 달라고 기도하세요.”</p>");
  }
}
