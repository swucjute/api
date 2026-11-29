package com.swucjute.api.domain.worship.summary;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

class ProviderContractTest {
  ObjectMapper mapper = new ObjectMapper();

  SummarySettings configured() {
    var s = new SummarySettings();
    s.setApiKey("fake");
    s.setModel("test-model");
    s.setClientId("fake-client");
    s.setClientSecret("fake-secret");
    s.setRefreshToken("fake-refresh");
    s.setChannelId("our-channel");
    return s;
  }

  @Test
  void ownedChannelUsesOauthAndPrefersUploadedKoreanTrack() throws Exception {
    var http = spy(new ProviderHttp(mapper));
    doReturn(
            mapper.readTree("{\"access_token\":\"fake-access\"}"),
            mapper.readTree(
                "{\"items\":[{\"snippet\":{\"channelId\":\"our-channel\",\"title\":\"원제목\"}}]}"),
            mapper.readTree(
                """
      {"items":[
        {"id":"auto","snippet":{"language":"ko","status":"serving","trackKind":"asr"}},
        {"id":"english","snippet":{"language":"en","status":"serving","trackKind":"standard"}},
        {"id":"uploaded","snippet":{"language":"ko","status":"serving","trackKind":"standard"}}]}
      """))
        .when(http)
        .json(any(), any());
    doReturn(TranscriptTest.SRT).when(http).send(any(), anyInt(), any());
    var transcript = new YoutubeCaptions(http, configured()).download("abcdefghijk");
    assertThat(transcript.metadata().youtubeTitle()).isEqualTo("원제목");
    assertThat(transcript.trackId()).isEqualTo("uploaded");
    assertThat(transcript.source()).isEqualTo("UPLOADED_CAPTION");
    verify(http)
        .send(
            argThat(
                r ->
                    r.uri().toString().endsWith("/uploaded?tfmt=srt")
                        && r.headers()
                            .firstValue("Authorization")
                            .orElse("")
                            .equals("Bearer fake-access")),
            anyInt(),
            eq("YOUTUBE"));
  }

  @Test
  void foreignChannelStopsBeforeDownloadingCaptions() throws Exception {
    var http = spy(new ProviderHttp(mapper));
    doReturn(
            mapper.readTree("{\"access_token\":\"fake\"}"),
            mapper.readTree("{\"items\":[{\"snippet\":{\"channelId\":\"other\"}}]}"))
        .when(http)
        .json(any(), any());
    assertThatThrownBy(() -> new YoutubeCaptions(http, configured()).download("abcdefghijk"))
        .isInstanceOf(PipelineFailure.class)
        .hasMessage("CHANNEL_MISMATCH");
    verify(http, never()).send(any(), anyInt(), any());
  }

  @Test
  void rejectsTruncatedModelResponseAndOutOfBoundsSelection() throws Exception {
    var http = spy(new ProviderHttp(mapper));
    var ai = new ClaudeSummaryAi(http, configured());
    var transcript = Transcript.parseSrt("t", "AUTO_CAPTION", TranscriptTest.SRT);
    doReturn(mapper.readTree("{\"stop_reason\":\"max_tokens\",\"content\":[]}"))
        .when(http)
        .json(any(), any());
    assertThatThrownBy(() -> ai.select(transcript, "test-model"))
        .hasMessage("AI_INCOMPLETE_RESPONSE");
    doReturn(
            mapper.readTree(
                """
      {"stop_reason":"tool_use","content":[{"type":"tool_use","name":"submit_result","input":{"found":true,"startId":2,"endId":999}}]}
      """))
        .when(http)
        .json(any(), any());
    assertThatThrownBy(() -> ai.select(transcript, "test-model"))
        .hasMessage("INVALID_SERMON_RANGE");
  }

  @Test
  void rejectsEmptySummaryAndOversizeInputBeforeCallingProvider() throws Exception {
    var http = spy(new ProviderHttp(mapper));
    var settings = configured();
    var ai = new ClaudeSummaryAi(http, settings);
    doReturn(
            mapper.readTree(
                """
      {"stop_reason":"tool_use","content":[{"type":"tool_use","name":"submit_result","input":{"summary":" "}}]}
      """))
        .when(http)
        .json(any(), any());
    var cues = Transcript.parseSrt("t", "AUTO_CAPTION", TranscriptTest.SRT).cues();
    assertThatThrownBy(() -> ai.summarize(cues, "test-model")).hasMessage("AI_INVALID_SUMMARY");
    clearInvocations(http);
    settings.setMaxTranscriptChars(10);
    assertThatThrownBy(() -> ai.summarize(cues, "test-model")).hasMessage("TRANSCRIPT_TOO_LONG");
    verify(http, never()).json(any(), any());
  }

  @Test
  void sendsOfficialMetadataAlongsideSermonAndRejectsGeneratedTitle() throws Exception {
    var http = spy(new ProviderHttp(mapper));
    var ai = new ClaudeSummaryAi(http, configured());
    var metadata = SermonMetadata.fromYoutubeTitle(SermonMetadataTest.TITLE);
    var cues = Transcript.parseSrt("t", "AUTO_CAPTION", TranscriptTest.SRT).extract(2, 3);
    doReturn(
            mapper.readTree(
                "{\"stop_reason\":\"tool_use\",\"content\":[{\"type\":\"tool_use\",\"name\":\"submit_result\",\"input\":{\"summary\":\"### 3줄 요약\\n내용\"}}]}"))
        .when(http)
        .json(any(), any());
    assertThat(ai.summarize(cues, metadata, "test-model").text()).startsWith("### 3줄 요약");
    verify(http)
        .encode(
            argThat(
                value ->
                    value instanceof java.util.Map<?, ?> m
                        && metadata.equals(m.get("metadata"))
                        && cues.equals(m.get("sermon"))));
    doReturn(
            mapper.readTree(
                "{\"stop_reason\":\"tool_use\",\"content\":[{\"type\":\"tool_use\",\"name\":\"submit_result\",\"input\":{\"summary\":\"# 내가 여기 있습니다\"}}]}"))
        .when(http)
        .json(any(), any());
    assertThatThrownBy(() -> ai.summarize(cues, metadata, "test-model"))
        .hasMessage("AI_INVALID_SUMMARY");
  }
}
