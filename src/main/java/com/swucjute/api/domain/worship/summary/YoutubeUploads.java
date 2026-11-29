package com.swucjute.api.domain.worship.summary;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class YoutubeUploads {
  private final YoutubeCaptions captions;
  private final ProviderHttp http;
  private final SummarySettings settings;
  private final YoutubeDiscoverySettings discovery;

  public record Video(
      String id,
      String title,
      Instant publishedAt,
      Instant worshipAt,
      boolean finished,
      String reason) {}

  public record Batch(List<Video> videos, boolean truncated) {}

  JsonNode get(String access, String path) {
    return http.json(
        ProviderHttp.request("https://www.googleapis.com/youtube/v3/" + path)
            .header("Authorization", "Bearer " + access)
            .GET()
            .build(),
        "YOUTUBE");
  }

  public Batch recent(Instant now) {
    String access = captions.accessToken();
    var channels =
        get(
            access,
            "channels?part=contentDetails&id=" + YoutubeCaptions.encode(settings.getChannelId()));
    var items = channels.path("items");
    if (items.size() != 1 || !settings.getChannelId().equals(items.get(0).path("id").asText()))
      throw new PipelineFailure("CHANNEL_MISMATCH", false);
    String playlist =
        items.get(0).path("contentDetails").path("relatedPlaylists").path("uploads").asText();
    if (playlist.isBlank()) throw new PipelineFailure("UPLOADS_PLAYLIST_MISSING", false);
    String page = "";
    var found = new LinkedHashMap<String, Video>();
    for (int n = 0; n < discovery.getMaxPages(); n++) {
      var list =
          get(
              access,
              "playlistItems?part=contentDetails&maxResults=50&playlistId="
                  + YoutubeCaptions.encode(playlist)
                  + "&pageToken="
                  + YoutubeCaptions.encode(page));
      var ids = new ArrayList<String>();
      for (var item : list.path("items")) {
        String id = item.path("contentDetails").path("videoId").asText();
        if (id.matches("[A-Za-z0-9_-]{11}")) ids.add(id);
      }
      if (!ids.isEmpty()) {
        var videos =
            get(
                access,
                "videos?part=snippet,status,liveStreamingDetails&id=" + String.join(",", ids));
        for (var node : videos.path("items")) {
          Video v = eligible(node, now);
          if (v != null) found.put(v.id(), v);
        }
      }
      page = list.path("nextPageToken").asText();
      if (page.isBlank()) return new Batch(List.copyOf(found.values()), false);
      // No publishedAt early exit: archived streams may be inserted/reordered later.
    }
    return new Batch(List.copyOf(found.values()), true);
  }

  public Video refresh(String id, Instant now) {
    var items =
        get(
                captions.accessToken(),
                "videos?part=snippet,status,liveStreamingDetails&id=" + YoutubeCaptions.encode(id))
            .path("items");
    return items.size() == 1 ? eligible(items.get(0), now) : null;
  }

  Video eligible(JsonNode node, Instant now) {
    var snippet = node.path("snippet");
    String title = snippet.path("title").asText();
    if (!settings.getChannelId().equals(snippet.path("channelId").asText())
        || !title.startsWith(discovery.getTitlePrefix())
        || !"public".equals(node.path("status").path("privacyStatus").asText())) return null;
    String id = node.path("id").asText();
    if (!id.matches("[A-Za-z0-9_-]{11}")) throw new PipelineFailure("VIDEO_INVALID_ID", false);
    Instant published = parse(snippet.path("publishedAt").asText());
    var live = node.path("liveStreamingDetails");
    Instant start = optional(live.path("actualStartTime").asText());
    Instant end = optional(live.path("actualEndTime").asText());
    Instant scheduled = optional(live.path("scheduledStartTime").asText());
    Instant at = start != null ? start : scheduled != null ? scheduled : published;
    if (at.isBefore(now.minus(Duration.ofDays(discovery.getLookbackDays())))
        && published.isBefore(now.minus(Duration.ofDays(discovery.getLookbackDays())))) return null;
    if (at.isAfter(now.plus(Duration.ofDays(1)))) return null;
    String liveState = snippet.path("liveBroadcastContent").asText();
    boolean ready =
        !"live".equals(liveState)
            && !"upcoming".equals(liveState)
            && (!node.has("liveStreamingDetails") || end != null)
            && !at.isAfter(now)
            && (end == null || !end.isAfter(now))
            && "processed".equals(node.path("status").path("uploadStatus").asText());
    return new Video(id, title, published, at, ready, ready ? null : "VIDEO_NOT_FINISHED");
  }

  public boolean hasKoreanCaptions(String id) {
    var tracks =
        get(captions.accessToken(), "captions?part=snippet&videoId=" + YoutubeCaptions.encode(id));
    for (var t : tracks.path("items")) {
      var s = t.path("snippet");
      if (s.path("language").asText().matches("ko(?:-.*)?")
          && "serving".equals(s.path("status").asText())
          && !s.path("isDraft").asBoolean()) return true;
    }
    return false;
  }

  private static Instant optional(String text) {
    return text.isBlank() ? null : parse(text);
  }

  private static Instant parse(String text) {
    try {
      return Instant.parse(text);
    } catch (DateTimeException e) {
      throw new PipelineFailure("VIDEO_INVALID_TIME", false);
    }
  }
}
