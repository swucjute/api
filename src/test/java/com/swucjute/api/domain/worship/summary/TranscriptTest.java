package com.swucjute.api.domain.worship.summary;

import static org.assertj.core.api.Assertions.*;

import org.junit.jupiter.api.Test;

class TranscriptTest {
  static final String SRT =
      """
      7
      00:00:00,000 --> 00:00:10,000
      찬양

      12
      00:00:10,000 --> 00:00:20,000
      설교 첫 문장입니다.
      이어지는 원문입니다.

      14
      00:00:20,000 --> 00:00:30,000
      설교 끝입니다.

      19
      00:00:30,000 --> 00:00:40,000
      광고
      """;

  @Test
  void extractsExactOriginalCuesWithStableIds() {
    var t = Transcript.parseSrt("track", "AUTO_CAPTION", SRT.replace("\n", "\r\n"));
    assertThat(t.cues()).hasSize(4);
    assertThat(Transcript.text(t.extract(2, 3))).isEqualTo("설교 첫 문장입니다.\n이어지는 원문입니다.\n설교 끝입니다.");
    assertThat(t.extractTime(10000, 30000)).containsExactlyElementsOf(t.extract(2, 3));
  }

  @Test
  void rejectsInvalidRangesAndTimestamps() {
    var t = Transcript.parseSrt("track", "AUTO_CAPTION", SRT);
    assertThatThrownBy(() -> t.extract(0, 2)).isInstanceOf(PipelineFailure.class);
    assertThatThrownBy(() -> t.extract(3, 2)).isInstanceOf(PipelineFailure.class);
    assertThatThrownBy(() -> t.extract(1, 5)).isInstanceOf(PipelineFailure.class);
    assertThatThrownBy(() -> t.extractTime(0, 41000)).isInstanceOf(PipelineFailure.class);
    assertThatThrownBy(
            () -> Transcript.parseSrt("t", "s", SRT.replace("00:00:20,000", "00:99:20,000")))
        .isInstanceOf(PipelineFailure.class);
  }

  @Test
  void validatesYoutubeHostsRatherThanFetchingArbitraryUrls() {
    assertThat(YoutubeVideoId.parse("https://youtu.be/abcdefghijk?t=100")).isEqualTo("abcdefghijk");
    assertThat(YoutubeVideoId.parse("https://www.youtube.com/live/abcdefghijk"))
        .isEqualTo("abcdefghijk");
    assertThatThrownBy(
            () -> YoutubeVideoId.parse("https://youtube.com.evil.example/watch?v=abcdefghijk"))
        .isInstanceOf(RuntimeException.class);
    assertThatThrownBy(
            () -> YoutubeVideoId.parse("https://youtube.com@127.0.0.1/watch?v=abcdefghijk"))
        .isInstanceOf(RuntimeException.class);
    assertThatThrownBy(() -> YoutubeVideoId.parse("file:///tmp/video"))
        .isInstanceOf(RuntimeException.class);
  }
}
