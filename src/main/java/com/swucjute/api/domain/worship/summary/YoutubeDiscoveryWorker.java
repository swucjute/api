package com.swucjute.api.domain.worship.summary;

import java.time.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class YoutubeDiscoveryWorker {
  private final SummarySettings settings;
  private final YoutubeDiscoveryService service;
  private final YoutubeUploads uploads;

  @Scheduled(fixedDelayString = "${worship.discovery.poll-ms:60000}")
  public void poll() {
    if (!settings.isWorkerEnabled()) return;
    String token;
    try {
      token = service.claim();
    } catch (Exception e) {
      log.warn("YouTube discovery unavailable ({})", e.getClass().getSimpleName());
      return;
    }
    if (token == null) return;
    String error = null;
    try {
      var batch = uploads.recent(Instant.now());
      if (batch.truncated()) error = "SCAN_PAGE_LIMIT";
      for (var video : batch.videos()) service.remember(token, video);
      for (var d : service.pending()) {
        service.heartbeat(token);
        try {
          if (!settings.getChannelId().equals(d.getChannelId())) {
            service.defer(token, d.getVideoId(), "CHANNEL_CHANGED", false);
            continue;
          }
          if (service.skipExisting(token, d.getVideoId())) continue;
          // Revalidate title, visibility and live state even for records from previous scans.
          var v = uploads.refresh(d.getVideoId(), Instant.now());
          if (v == null) service.defer(token, d.getVideoId(), "VIDEO_NO_LONGER_ELIGIBLE", false);
          else if (!v.finished()) service.defer(token, v.id(), "VIDEO_NOT_FINISHED", true);
          else if (!uploads.hasKoreanCaptions(v.id()))
            service.defer(token, v.id(), "CAPTION_NOT_READY", true);
          else service.importReady(token, v);
        } catch (PipelineFailure e) {
          service.defer(token, d.getVideoId(), e.getCode(), e.isRetryable());
        } catch (com.swucjute.api.global.exception.CustomException e) {
          service.defer(token, d.getVideoId(), "SUMMARY_CONFIGURATION_REQUIRED", true);
        } catch (org.springframework.dao.DataIntegrityViolationException e) {
          // A manual insertion may have won the unique-video race. Recheck next scan.
          service.defer(token, d.getVideoId(), "DATABASE_CONFLICT", true);
        }
      }
    } catch (PipelineFailure e) {
      error = e.getCode();
    } catch (Exception e) {
      error = "DISCOVERY_INTERNAL_ERROR";
    }
    try {
      service.finish(token, error);
    } catch (Exception e) {
      log.warn("YouTube discovery lease lost ({})", e.getClass().getSimpleName());
    }
    if (error != null) log.warn("YouTube discovery: {}", error);
  }
}
