package com.swucjute.api.domain.worship.summary;

import static org.assertj.core.api.Assertions.*;

import org.junit.jupiter.api.Test;

class SermonMetadataTest {
  static final String TITLE = "[주뜨청년부 주일예배] \"내가 여기 있나이다\" (창 22:1~3)_김요한 목사님";

  @Test
  void preservesOfficialLabelsAndDoesNotModernizeTitle() {
    var metadata = SermonMetadata.fromYoutubeTitle(TITLE);
    assertThat(metadata.youtubeTitle()).isEqualTo(TITLE);
    assertThat(metadata.sermonTitle()).isEqualTo("내가 여기 있나이다");
    assertThat(metadata.verseReference()).isEqualTo("창 22:1~3");
    assertThat(metadata.preacherName()).isEqualTo("김요한 목사님");
    assertThat(metadata.render("### 3줄 요약\n내용"))
        .startsWith("# 내가 여기 있나이다\n\n**본문 | 창 22:1\\~3**\n\n설교자 | 김요한 목사님");
  }

  @Test
  void unusualTitlesStayVerbatimWithoutGuessingVerseOrPreacher() {
    var metadata = SermonMetadata.fromYoutubeTitle("특별 예배 (가을)");
    assertThat(metadata.sermonTitle()).isEqualTo("특별 예배 (가을)");
    assertThat(metadata.verseReference()).isNull();
    assertThat(metadata.preacherName()).isNull();
    var html = SermonMetadata.fromYoutubeTitle("<script>test</script>");
    assertThat(html.render("본문")).doesNotContain("<script>");
    assertThat(html.youtubeTitle()).isEqualTo("<script>test</script>");
  }
}
