package com.swucjute.api.domain.worship.summary;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.*;
import org.junit.jupiter.api.Test;

class YoutubeUploadsTest {
  final SummarySettings summary = new SummarySettings();
  final YoutubeDiscoverySettings discovery = new YoutubeDiscoverySettings();
  final ProviderHttp http = mock(ProviderHttp.class);
  final YoutubeCaptions captions = mock(YoutubeCaptions.class);
  final ObjectMapper mapper = new ObjectMapper();
  final YoutubeUploads uploads = new YoutubeUploads(captions, http, summary, discovery);
  final Instant now = Instant.parse("2026-08-31T00:00:00Z");

  String video(String extras) {
    return """
      {"id":"5fY27QOilNI","snippet":{"channelId":"our-channel","title":"[주뜨청년부 주일예배] 제목",
        "publishedAt":"2026-08-30T18:57:46Z","liveBroadcastContent":"none"},
       "status":{"privacyStatus":"public","uploadStatus":"processed"}%s}
      """
        .formatted(extras);
  }

  @Test
  void archivedLiveUsesActualSundayInsteadOfMondayPublication() throws Exception {
    summary.setChannelId("our-channel");
    var v =
        uploads.eligible(
            mapper.readTree(
                video(
                    """
      ,"liveStreamingDetails":{"actualStartTime":"2026-08-30T04:55:08Z","actualEndTime":"2026-08-30T06:35:41Z"}
      """)),
            now);
    assertThat(v.finished()).isTrue();
    assertThat(v.worshipAt().atZone(YoutubeDiscoverySettings.ZONE).getDayOfWeek())
        .isEqualTo(DayOfWeek.SUNDAY);
    assertThat(v.publishedAt().atZone(YoutubeDiscoverySettings.ZONE).getDayOfWeek())
        .isEqualTo(DayOfWeek.MONDAY);
    var ordinary = uploads.eligible(mapper.readTree(video("")), now);
    assertThat(ordinary.finished()).isTrue();
    assertThat(ordinary.worshipAt()).isEqualTo(ordinary.publishedAt());
  }

  @Test
  void excludesForeignPrivateOldAndUnrelatedAndWaitsForLiveEnd() throws Exception {
    summary.setChannelId("our-channel");
    assertThat(
            uploads.eligible(
                mapper.readTree(video("").replace("our-channel", "other-channel")), now))
        .isNull();
    assertThat(uploads.eligible(mapper.readTree(video("").replace("public", "private")), now))
        .isNull();
    assertThat(uploads.eligible(mapper.readTree(video("").replace("주일예배", "찬양")), now)).isNull();
    assertThat(
            uploads.eligible(mapper.readTree(video("").replace("2026-08-30", "2026-07-30")), now))
        .isNull();
    assertThat(
            uploads
                .eligible(
                    mapper.readTree(
                        video(
                            ",\"liveStreamingDetails\":{\"actualStartTime\":\"2026-08-30T04:55:08Z\"}")),
                    now)
                .finished())
        .isFalse();
    assertThat(
            uploads
                .eligible(mapper.readTree(video("").replace("none", "upcoming")), now)
                .finished())
        .isFalse();
  }

  @Test
  void paginatesUploadsAndChecksRealVideoMetadata() throws Exception {
    summary.setChannelId("our-channel");
    when(captions.accessToken()).thenReturn("fake");
    when(http.json(any(), eq("YOUTUBE")))
        .thenReturn(
            mapper.readTree(
                "{\"items\":[{\"id\":\"our-channel\",\"contentDetails\":{\"relatedPlaylists\":{\"uploads\":\"uploads\"}}}]}"),
            mapper.readTree(
                "{\"items\":[{\"contentDetails\":{\"videoId\":\"5fY27QOilNI\"}}],\"nextPageToken\":\"page2\"}"),
            mapper.readTree("{\"items\":[" + video("") + "]}"),
            mapper.readTree("{\"items\":[]}"));
    var batch = uploads.recent(now);
    assertThat(batch.videos()).hasSize(1);
    assertThat(batch.truncated()).isFalse();
    verify(http).json(argThat(r -> r.uri().toString().contains("pageToken=page2")), eq("YOUTUBE"));
  }

  @Test
  void schedulesOnlyMondayMorningWithoutSupplementalScans() {
    var sunday = Instant.parse("2026-09-06T09:00:00Z");
    var monday = Instant.parse("2026-09-06T21:00:00Z");
    assertThat(discovery.nextSlot(sunday)).isEqualTo(monday);
    assertThat(discovery.nextSlot(monday)).isEqualTo(Instant.parse("2026-09-13T21:00:00Z"));
    var state = new YoutubeDiscoveryState();
    state.alignSchedule(discovery, sunday);
    assertThat(state.claim(sunday, true)).isNull();
    assertThat(state.claim(monday, true)).isNotNull();
    state.finish(monday, discovery.nextSlot(monday), "CAPTION_NOT_READY");
    assertThat(state.claim(monday.plusSeconds(1800), true)).isNull();
    state.finish(sunday, sunday.plusSeconds(1800), null);
    state.alignSchedule(discovery, sunday);
    assertThat(state.getNextRunAt()).isEqualTo(monday);
    state.request();
    assertThat(state.claim(sunday, false)).isNotNull();
  }
}
