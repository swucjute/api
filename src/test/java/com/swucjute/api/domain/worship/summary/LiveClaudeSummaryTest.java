package com.swucjute.api.domain.worship.summary;

import static org.assertj.core.api.Assertions.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.*;
import java.time.Instant;
import java.util.*;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

/** Explicitly enabled paid provider smoke test; does not write to application databases. */
@Slf4j
@EnabledIfEnvironmentVariable(named = "CLAUDE_SUMMARY_LIVE_TEST", matches = "true")
class LiveClaudeSummaryTest {
  @Test
  void downloadsSelectsAndSummarizesWithActualServerClients() throws Exception {
    var settings = new SummarySettings();
    settings.setApiKey(System.getenv().getOrDefault("ANTHROPIC_API_KEY", ""));
    settings.setModel(System.getenv().getOrDefault("SUMMARY_MODEL", ""));
    settings.setClientId(System.getenv().getOrDefault("YOUTUBE_CLIENT_ID", ""));
    settings.setClientSecret(System.getenv().getOrDefault("YOUTUBE_CLIENT_SECRET", ""));
    settings.setRefreshToken(System.getenv().getOrDefault("YOUTUBE_REFRESH_TOKEN", ""));
    settings.setChannelId(System.getenv().getOrDefault("YOUTUBE_CHANNEL_ID", ""));
    assertThat(settings.getApiKey().isBlank()).as("ANTHROPIC_API_KEY must be configured").isFalse();
    String video = System.getenv().getOrDefault("SUMMARY_TEST_VIDEO_ID", "TPZAmCs3eFg");
    assertThat(video.matches("[A-Za-z0-9_-]{11}")).isTrue();
    var mapper = new ObjectMapper().findAndRegisterModules();
    var captures = Path.of(".youtube-test", "claude-responses-" + Instant.now().toEpochMilli());
    Files.createDirectories(captures);
    var http =
        new ProviderHttp(mapper) {
          int sequence;

          @Override
          public com.fasterxml.jackson.databind.JsonNode json(
              java.net.http.HttpRequest request, String provider) {
            var response = super.json(request, provider);
            if ("AI".equals(provider) && request.uri().getPath().equals("/v1/messages")) {
              try {
                Files.writeString(
                    captures.resolve((++sequence) + "-response.json"), encode(response));
              } catch (java.io.IOException e) {
                throw new java.io.UncheckedIOException(e);
              }
            }
            return response;
          }
        };
    if (settings.getModel().isBlank()) {
      var models =
          http.json(
              ProviderHttp.request("https://api.anthropic.com/v1/models?limit=1000")
                  .header("x-api-key", settings.getApiKey())
                  .header("anthropic-version", "2023-06-01")
                  .GET()
                  .build(),
              "AI");
      for (var model : models.path("data")) {
        if (model.path("id").asText().contains("sonnet")) {
          settings.setModel(model.path("id").asText());
          break;
        }
      }
      assertThat(settings.getModel()).as("Set SUMMARY_MODEL to an available model ID").isNotBlank();
    }
    log.info("Live summary test: video={}, model={}", video, settings.getModel());
    var transcript = new YoutubeCaptions(http, settings).download(video);
    log.info("Caption download complete: {} cues", transcript.cues().size());
    var ai = new ClaudeSummaryAi(http, settings);
    var selection = ai.select(transcript, settings.getModel());
    var doc =
        SummaryTranscript.create(
                1L, video, transcript, selection.startId(), selection.endId(), "local-smoke")
            .withScope(selection.scope());
    var output = Path.of(".youtube-test", video + "-cardnews-" + Instant.now().toEpochMilli());
    Files.createDirectories(output);
    var stem = ContentFilename.stem(transcript.metadata());
    var date =
        transcript
            .metadata()
            .worshipDate()
            .format(java.time.format.DateTimeFormatter.BASIC_ISO_DATE);
    Files.writeString(
        output.resolve("sermon_" + stem + "_" + date + ".srt"), Transcript.srt(doc.selectedCues()));
    Files.writeString(
        output.resolve("selection.json"),
        mapper.writerWithDefaultPrettyPrinter().writeValueAsString(doc.scope()));
    log.info("Scope selected: {}. Generating weekly content.", doc.scope());
    var result = ai.compose(doc, settings.getModel());
    var pages = new CardnewsRenderer().render(result.content(), transcript.metadata());
    Files.writeString(output.resolve("cardnews_" + stem + ".html"), pages.deck());
    Files.writeString(output.resolve("card_" + stem + "_bullet.html"), pages.bullet());
    Files.writeString(output.resolve("card_" + stem + "_prose.html"), pages.prose());
    Files.writeString(output.resolve("app-summary.txt"), result.text());
    Files.writeString(
        output.resolve("content.json"),
        mapper.writerWithDefaultPrettyPrinter().writeValueAsString(result.content()));
    Files.writeString(
        output.resolve("report.json"),
        mapper
            .writerWithDefaultPrettyPrinter()
            .writeValueAsString(
                Map.of(
                    "videoId",
                    video,
                    "model",
                    settings.getModel(),
                    "metadata",
                    transcript.metadata(),
                    "scope",
                    doc.scope(),
                    "inputTokens",
                    selection.inputTokens() + result.inputTokens(),
                    "outputTokens",
                    selection.outputTokens() + result.outputTokens())));
    log.info("Cardnews, SRT and report saved: {}", output.toAbsolutePath());
  }
}
