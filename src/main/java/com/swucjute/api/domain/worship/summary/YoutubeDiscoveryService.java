package com.swucjute.api.domain.worship.summary;

import com.swucjute.api.domain.worship.dto.WorshipSaveRequest;
import com.swucjute.api.domain.worship.entity.Worship;
import com.swucjute.api.domain.worship.repository.WorshipRepository;
import com.swucjute.api.domain.worship.summary.repository.*;
import com.swucjute.api.global.exception.*;
import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class YoutubeDiscoveryService {
  private final YoutubeDiscoveryStateRepository states;
  private final YoutubeDiscoveryRepository discoveries;
  private final WorshipRepository worships;
  private final SummaryPipelineService pipeline;
  private final YoutubeDiscoverySettings settings;
  private final SummarySettings summary;

  private YoutubeDiscoveryState lock() {
    return states
        .lock()
        .orElseThrow(() -> new PipelineFailure("DISCOVERY_MIGRATION_REQUIRED", false));
  }

  private YoutubeDiscoveryState owned(String token) {
    var s = lock();
    if (!s.owns(token, Instant.now())) throw new PipelineFailure("STALE_DISCOVERY_SCAN", false);
    return s;
  }

  @Transactional
  public String claim() {
    var state = lock();
    var now = Instant.now();
    state.alignSchedule(settings, now);
    return state.claim(now, settings.isEnabled());
  }

  @Transactional
  public void heartbeat(String token) {
    owned(token).renew(Instant.now());
  }

  @Transactional
  public Object request(String retryVideoId) {
    if (!summary.isWorkerEnabled()) throw new CustomException(ErrorCode.SUMMARY_NOT_CONFIGURED);
    var s = lock();
    if (retryVideoId != null) {
      discoveries
          .findById(retryVideoId)
          .orElseThrow(() -> new CustomException(ErrorCode.NOT_FOUND))
          .retry(Instant.now());
    }
    s.request();
    return Map.of("status", "QUEUED");
  }

  @Transactional
  public void remember(String token, YoutubeUploads.Video video) {
    owned(token);
    var d = discoveries.findById(video.id()).orElse(null);
    if (d == null)
      discoveries.save(new YoutubeDiscovery(video, summary.getChannelId(), Instant.now()));
    else if (d.getState() == YoutubeDiscovery.State.WAITING) d.update(video, Instant.now());
  }

  @Transactional(readOnly = true)
  public List<YoutubeDiscovery> pending() {
    return discoveries.findByStateOrderByFirstSeenAtAsc(
        YoutubeDiscovery.State.WAITING, PageRequest.of(0, 100));
  }

  @Transactional
  public void defer(String token, String id, String reason, boolean retryable) {
    owned(token);
    var d = discoveries.findById(id).orElseThrow();
    if (d.getState() != YoutubeDiscovery.State.WAITING) return;
    var now = Instant.now();
    d.checked(reason, now);
    if (!retryable
        || !now.isBefore(d.getFirstSeenAt().plus(Duration.ofHours(settings.getWaitHours()))))
      d.finish(YoutubeDiscovery.State.REVIEW_REQUIRED, reason, null, now);
  }

  @Transactional
  public boolean skipExisting(String token, String id) {
    owned(token);
    var existing = worships.findByYoutubeVideoId(id);
    if (existing.isEmpty()) return false;
    var d = discoveries.findById(id).orElseThrow();
    if (d.getState() == YoutubeDiscovery.State.WAITING)
      d.finish(
          YoutubeDiscovery.State.SKIPPED,
          "EXISTING_WORSHIP",
          existing.get().getId(),
          Instant.now());
    return true;
  }

  @Transactional
  public void importReady(String token, YoutubeUploads.Video video) {
    owned(token);
    var d = discoveries.findById(video.id()).orElseThrow();
    if (d.getState() != YoutubeDiscovery.State.WAITING || !video.finished()) return;
    d.update(video, Instant.now());
    // Include soft-deleted rows: discovery must not resurrect an administrator's deletion.
    var existing = worships.findByYoutubeVideoId(video.id());
    if (existing.isPresent()) {
      d.finish(
          YoutubeDiscovery.State.SKIPPED,
          "EXISTING_WORSHIP",
          existing.get().getId(),
          Instant.now());
      return;
    }
    var metadata = SermonMetadata.fromYoutubeTitle(video.title());
    if (metadata.verseReference() == null
        || metadata.preacherName() == null
        || metadata.sermonTitle().length() > 150
        || metadata.verseReference().length() > 100
        || metadata.preacherName().length() > 50) {
      d.finish(
          YoutubeDiscovery.State.REVIEW_REQUIRED, "TITLE_REVIEW_REQUIRED", null, Instant.now());
      return;
    }
    var w =
        worships.saveAndFlush(
            Worship.create(
                new WorshipSaveRequest(
                    metadata.sermonTitle(),
                    LocalDateTime.ofInstant(video.worshipAt(), YoutubeDiscoverySettings.ZONE),
                    metadata.preacherName(),
                    metadata.verseReference(),
                    null,
                    "https://www.youtube.com/watch?v=" + video.id(),
                    "DRAFT",
                    null,
                    null,
                    null)));
    pipeline.enqueueDiscovered(w.getId());
    d.finish(YoutubeDiscovery.State.IMPORTED, null, w.getId(), Instant.now());
  }

  @Transactional
  public void finish(String token, String error) {
    var s = owned(token);
    var now = Instant.now();
    Instant next = settings.nextSlot(now);
    s.finish(now, next, error);
  }

  @Transactional(readOnly = true)
  public Object status(int page, int size) {
    if (page < 0 || size < 1 || size > 100) throw new CustomException(ErrorCode.INVALID_INPUT);
    var s =
        states
            .findById(1L)
            .orElseThrow(() -> new PipelineFailure("DISCOVERY_MIGRATION_REQUIRED", false));
    var result = new LinkedHashMap<String, Object>();
    result.put("enabled", settings.isEnabled());
    result.put("autoPublish", settings.isAutoPublish());
    result.put("requested", s.isRequested());
    result.put("running", s.getLeaseUntil() != null && s.getLeaseUntil().isAfter(Instant.now()));
    result.put("nextRunAt", s.getNextRunAt());
    result.put("lastStartedAt", s.getLastStartedAt());
    result.put("lastCompletedAt", s.getLastCompletedAt());
    result.put("lastError", s.getLastError());
    result.put("videos", discoveries.findAllByOrderByFirstSeenAtDesc(PageRequest.of(page, size)));
    return result;
  }
}
