package com.swucjute.api.domain.worship.summary;

import java.net.URLEncoder;
import java.net.http.HttpRequest;
import java.nio.charset.StandardCharsets;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class YoutubeCaptions {
  private final ProviderHttp http;
  private final SummarySettings settings;

  public Transcript download(String videoId) {
    String access = accessToken();
    var video =
        http.json(
            ProviderHttp.request(
                    "https://www.googleapis.com/youtube/v3/videos?part=snippet,liveStreamingDetails&id="
                        + encode(videoId))
                .header("Authorization", "Bearer " + access)
                .GET()
                .build(),
            "YOUTUBE");
    if (video.path("items").size() != 1) throw new PipelineFailure("VIDEO_NOT_FOUND", false);
    if (!settings
        .getChannelId()
        .equals(video.path("items").get(0).path("snippet").path("channelId").asText()))
      throw new PipelineFailure("CHANNEL_MISMATCH", false);
    var tracks =
        http.json(
            ProviderHttp.request(
                    "https://www.googleapis.com/youtube/v3/captions?part=snippet&videoId="
                        + encode(videoId))
                .header("Authorization", "Bearer " + access)
                .GET()
                .build(),
            "YOUTUBE");
    var candidates = new ArrayList<com.fasterxml.jackson.databind.JsonNode>();
    for (var track : tracks.path("items")) {
      var s = track.path("snippet");
      if (s.path("language").asText().matches("ko(?:-.*)?")
          && "serving".equals(s.path("status").asText())
          && !s.path("isDraft").asBoolean()) candidates.add(track);
    }
    candidates.sort(
        Comparator.comparing(
            t -> "ASR".equalsIgnoreCase(t.path("snippet").path("trackKind").asText())));
    if (candidates.isEmpty()) throw new PipelineFailure("CAPTION_NOT_FOUND", true);
    var track = candidates.get(0);
    String id = track.path("id").asText();
    String raw =
        http.send(
            ProviderHttp.request(
                    "https://www.googleapis.com/youtube/v3/captions/" + encode(id) + "?tfmt=srt")
                .header("Authorization", "Bearer " + access)
                .GET()
                .build(),
            settings.getMaxCaptionBytes(),
            "YOUTUBE");
    var transcript =
        Transcript.parseSrt(
                id,
                "ASR".equalsIgnoreCase(track.path("snippet").path("trackKind").asText())
                    ? "AUTO_CAPTION"
                    : "UPLOADED_CAPTION",
                raw)
            .withMetadata(
                SermonMetadata.fromYoutubeTitle(
                    video.path("items").get(0).path("snippet").path("title").asText()));
    var item = video.path("items").get(0);
    String date = item.path("liveStreamingDetails").path("actualStartTime").asText();
    if (date.isBlank()) date = item.path("snippet").path("publishedAt").asText();
    if (!date.isBlank()) {
      try {
        var reference =
            java.time.Instant.parse(date).atZone(YoutubeDiscoverySettings.ZONE).toLocalDate();
        transcript = transcript.withMetadata(WorshipDateResolver.resolve(transcript, reference));
      } catch (java.time.DateTimeException e) {
        throw new PipelineFailure("VIDEO_INVALID_TIME", false);
      }
    }
    return transcript;
  }

  String accessToken() {
    if (settings.getClientId().isBlank()
        || settings.getClientSecret().isBlank()
        || settings.getRefreshToken().isBlank()
        || settings.getChannelId().isBlank())
      throw new PipelineFailure("YOUTUBE_NOT_CONNECTED", false);
    String form =
        "grant_type=refresh_token&client_id="
            + encode(settings.getClientId())
            + "&client_secret="
            + encode(settings.getClientSecret())
            + "&refresh_token="
            + encode(settings.getRefreshToken());
    var token =
        http.json(
            ProviderHttp.request("https://oauth2.googleapis.com/token")
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form))
                .build(),
            "OAUTH");
    String access = token.path("access_token").asText();
    if (access.isBlank()) throw new PipelineFailure("OAUTH_INVALID_RESPONSE", false);
    return access;
  }

  static String encode(String v) {
    return URLEncoder.encode(v, StandardCharsets.UTF_8);
  }
}
