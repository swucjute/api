package com.swucjute.api.domain.worship.summary;

import static org.assertj.core.api.Assertions.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.*;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

/** Opt-in, read-only provider probe. Never enabled by the regular test suite. */
@EnabledIfEnvironmentVariable(named = "YOUTUBE_DISCOVERY_LIVE_TEST", matches = "true")
class LiveYoutubeDiscoveryTest {
  @Test
  void discoversRecentActualChannelUploadsWithoutCreatingWorshipsOrCallingAi() throws Exception {
    var settings = new SummarySettings();
    settings.setClientId(System.getenv("YOUTUBE_CLIENT_ID"));
    settings.setClientSecret(System.getenv("YOUTUBE_CLIENT_SECRET"));
    settings.setRefreshToken(System.getenv("YOUTUBE_REFRESH_TOKEN"));
    settings.setChannelId(System.getenv("YOUTUBE_CHANNEL_ID"));
    var mapper =
        new ObjectMapper()
            .findAndRegisterModules()
            .disable(com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    var http = new ProviderHttp(mapper);
    var uploads =
        new YoutubeUploads(
            new YoutubeCaptions(http, settings), http, settings, new YoutubeDiscoverySettings());
    var result = uploads.recent(Instant.now());
    assertThat(result.videos()).isNotEmpty();
    var path = Path.of(".youtube-test/discovery-preview.json");
    Files.createDirectories(path.getParent());
    Files.writeString(path, mapper.writerWithDefaultPrettyPrinter().writeValueAsString(result));
    System.out.println(
        "Discovery preview: "
            + result.videos().size()
            + " eligible videos; "
            + path.toAbsolutePath());
  }
}
