package com.swucjute.api.domain.worship.summary;

import com.swucjute.api.domain.worship.dto.*;
import com.swucjute.api.domain.worship.entity.*;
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
public class SummaryPipelineService {
  private final WorshipRepository worships;
  private final SummaryControlRepository controls;
  private final SummaryJobRepository jobs;
  private final SummaryVersionRepository versions;
  private final SummarySettings settings;
  private final ProviderHttp json;
  private final YoutubeDiscoverySettings discovery;

  private Worship lock(Long id) {
    return worships
        .lockById(id)
        .filter(w -> w.getDeletedAt() == null)
        .orElseThrow(() -> new CustomException(ErrorCode.WORSHIP_NOT_FOUND));
  }

  private SummaryControl control(Long id) {
    return controls.findById(id).orElseGet(() -> controls.save(new SummaryControl(id)));
  }

  private String actor(String actor) {
    if (actor == null || actor.length() > 100) throw new CustomException(ErrorCode.INVALID_INPUT);
    return actor;
  }

  @Transactional
  public SummaryJob enqueue(Long id, WorshipSummaryTriggerRequest request, String actor) {
    var w = lock(id);
    var c = control(id);
    if (c.getActiveJobId() != null) throw new CustomException(ErrorCode.SUMMARY_ALREADY_PROCESSING);
    if (w.getYoutubeVideoId() == null) throw new CustomException(ErrorCode.INVALID_INPUT);
    Long start = request == null ? null : request.startMs(),
        end = request == null ? null : request.endMs();
    if ((start == null) != (end == null) || (start != null && (start < 0 || end <= start)))
      throw new CustomException(ErrorCode.INVALID_INPUT);
    if (request != null
        && request.source() != null
        && !"AUTO_CAPTION".equals(request.source())
        && !"UPLOADED_CAPTION".equals(request.source()))
      throw new CustomException(ErrorCode.INVALID_INPUT);
    if (request != null && request.model() != null && !request.model().equals(settings.getModel()))
      throw new CustomException(ErrorCode.INVALID_INPUT);
    if (settings.getModel().isBlank()
        || settings.getModel().length() > 100
        || !"claude".equals(settings.getProvider())
        || settings.getApiKey().isBlank())
      throw new CustomException(ErrorCode.SUMMARY_NOT_CONFIGURED);
    String cached = null;
    if (request == null || !Boolean.TRUE.equals(request.refreshTranscript())) {
      var previous = jobs.findFirstByWorshipIdOrderByCreatedAtDesc(id);
      if (previous.isPresent() && previous.get().getGeneration() == c.getGeneration())
        cached = previous.get().getTranscriptDocId();
    }
    var j =
        SummaryJob.create(
            id,
            w.getYoutubeVideoId(),
            c,
            settings.getProvider(),
            settings.getModel(),
            actor(actor),
            start,
            end,
            Instant.now(),
            cached);
    jobs.save(j);
    c.activate(j.getId());
    return j;
  }

  @Transactional
  public void enqueueScheduled(Long id) {
    var w = lock(id);
    var c = control(id);
    // A schedule never retries exhausted jobs or overwrites manually authored content.
    if (w.getStatus() != WorshipStatus.PUBLISHED
        || w.getWorshipAt().isAfter(LocalDateTime.now(ZoneId.of("Asia/Seoul")))
        || c.getActiveJobId() != null
        || versions.existsByWorshipId(id)
        || jobs.existsByWorshipId(id)) return;
    enqueue(id, null, "SYSTEM");
  }

  @Transactional
  public SummaryJob enqueueDiscovered(Long id) {
    return enqueue(id, null, "SYSTEM_DISCOVERY");
  }

  @Transactional
  public void editorialChanged(Long id) {
    lock(id);
    control(id).edited();
  }

  @Transactional
  public SummaryJob claim(String id) {
    lock(jobs.worshipIdOf(id));
    // Refresh after acquiring the per-worship lock: another worker may have claimed it.
    var j = jobs.lockById(id).orElseThrow();
    var c = control(j.getWorshipId());
    Instant now = Instant.now();
    if (!j.due(now) || !Objects.equals(c.getActiveJobId(), id)) return null;
    if (j.getAttempts() >= settings.getMaxAttempts()) {
      j.fail("RETRY_EXHAUSTED", false, now, 0);
      c.release(id);
      return null;
    }
    j.claim(now, settings.getLeaseSeconds());
    return j;
  }

  private SummaryJob owned(String id, String token) {
    var w = lock(jobs.worshipIdOf(id));
    var j = jobs.lockById(id).orElseThrow();
    var c = control(j.getWorshipId());
    if (!j.owns(token, Instant.now())
        || !Objects.equals(c.getActiveJobId(), id)
        || j.getGeneration() != c.getGeneration()
        || !Objects.equals(w.getYoutubeVideoId(), j.getVideoId()))
      throw new PipelineFailure("STALE_JOB", false);
    return j;
  }

  @Transactional
  public void checkpoint(
      String id, String token, String stage, String doc, long input, long output) {
    owned(id, token)
        .checkpoint(stage, doc, Instant.now(), settings.getLeaseSeconds(), input, output);
  }

  @Transactional
  public void complete(
      String id, String token, SummaryAi.Result result, SummaryTranscript transcript) {
    complete(id, token, result, transcript, null);
  }

  @Transactional
  public void complete(
      String id,
      String token,
      SummaryAi.Result result,
      SummaryTranscript transcript,
      SummaryCardnews artifact) {
    var j = owned(id, token);
    var c = control(j.getWorshipId());
    if (!j.getId().equals(transcript.selectedForJobId())
        || !j.getWorshipId().equals(transcript.worshipId())
        || !j.getVideoId().equals(transcript.videoId()))
      throw new PipelineFailure("TRANSCRIPT_MISMATCH", false);
    if (result.text() == null
        || result.text().isBlank()
        || result.text().length() > settings.getMaxSummaryChars())
      throw new PipelineFailure("AI_INVALID_SUMMARY", false);
    var metadata = transcript.transcript().metadata();
    if (metadata == null) throw new PipelineFailure("VIDEO_TITLE_MISSING", false);
    if (result.content() != null) {
      result.content().validate(transcript);
      if (artifact == null
          || !j.getId().equals(artifact.jobId())
          || !j.getWorshipId().equals(artifact.worshipId()))
        throw new PipelineFailure("CARDNEWS_MISMATCH", false);
    }
    String rendered = result.content() == null ? metadata.render(result.text()) : result.text();
    if (rendered.length() > settings.getMaxSummaryChars())
      throw new PipelineFailure("AI_INVALID_SUMMARY", false);
    var selected = transcript.selectedCues();
    var v =
        versions.save(
            SummaryVersion.create(
                j.getWorshipId(),
                j.getGeneration(),
                id,
                rendered,
                result.content() == null
                    ? null
                    : String.join(
                        "\n",
                        result.content().prayers().stream()
                            .map(WeeklyContent.Prayer::text)
                            .toList()),
                result.content() == null
                    ? null
                    : json.encode(
                        result.content().prayers().stream()
                            .map(WeeklyContent.Prayer::text)
                            .toList()),
                transcript.transcript().source(),
                j.getModel(),
                j.getRequestedBy(),
                transcript.id(),
                selected.get(0).startMs(),
                selected.get(selected.size() - 1).endMs(),
                Instant.now()));
    v.attachMetadata(metadata);
    if (result.content() != null) v.attachContent(json.encode(result.content()), artifact.id());
    j.checkpoint(
        "DONE",
        transcript.id(),
        Instant.now(),
        settings.getLeaseSeconds(),
        result.inputTokens(),
        result.outputTokens());
    j.done(Instant.now());
    c.release(id);
    // Do not automatically replace an existing publication or a concurrent editorial change.
    boolean discovered = "SYSTEM_DISCOVERY".equals(j.getRequestedBy());
    if ((discovered ? discovery.isAutoPublish() : settings.isAutoPublish())
        && c.getPublishedVersionId() == null
        && c.getEditorialRevision() == j.getEditorialRevision()) {
      c.publish(v.getId());
      if (discovered) lock(j.getWorshipId()).publish();
    }
  }

  @Transactional
  public void fail(String id, String token, PipelineFailure failure) {
    SummaryJob j;
    try {
      j = owned(id, token);
    } catch (PipelineFailure | CustomException e) {
      return;
    }
    boolean retry = failure.isRetryable() && j.getAttempts() < settings.getMaxAttempts();
    j.fail(
        failure.getCode(),
        retry,
        Instant.now(),
        settings.getRetrySeconds() * Math.max(1, j.getAttempts()));
    if (!retry) control(j.getWorshipId()).release(id);
  }

  @Transactional
  public SummaryVersion manual(Long id, WorshipSummaryUpdateRequest request, String actor) {
    lock(id);
    var c = control(id);
    if (request == null
        || request.sermonSummary() == null
        || request.sermonSummary().isBlank()
        || request.sermonSummary().length() > settings.getMaxSummaryChars()
        || (request.prayerSummary() != null
            && request.prayerSummary().length() > settings.getMaxSummaryChars())
        || (request.prayerTopics() != null
            && (request.prayerTopics().size() > 30
                || request.prayerTopics().stream().anyMatch(t -> t == null || t.length() > 1000))))
      throw new CustomException(ErrorCode.INVALID_INPUT);
    c.edited();
    return versions.save(
        SummaryVersion.create(
            id,
            c.getGeneration(),
            null,
            request.sermonSummary(),
            request.prayerSummary(),
            request.prayerTopics() == null ? null : json.encode(request.prayerTopics()),
            "MANUAL",
            null,
            actor(actor),
            null,
            null,
            null,
            Instant.now()));
  }

  @Transactional
  public SummaryVersion publish(Long id, String versionId) {
    lock(id);
    var c = control(id);
    var v =
        versions
            .findById(versionId)
            .filter(x -> x.getWorshipId().equals(id) && x.getGeneration() == c.getGeneration())
            .orElseThrow(() -> new CustomException(ErrorCode.SUMMARY_NOT_FOUND));
    c.publish(v.getId());
    return v;
  }

  @Transactional
  public JobView cancel(Long worshipId, String jobId) {
    lock(worshipId);
    var c = control(worshipId);
    var job =
        jobs.findById(jobId)
            .filter(j -> j.getWorshipId().equals(worshipId))
            .orElseThrow(() -> new CustomException(ErrorCode.NOT_FOUND));
    if (job.getState() == SummaryJob.State.QUEUED
        || job.getState() == SummaryJob.State.RETRY_WAIT
        || job.getState() == SummaryJob.State.PROCESSING) {
      job.cancel(Instant.now());
      c.release(jobId);
    }
    return JobView.from(job);
  }

  @Transactional
  public void hide(Long id) {
    lock(id);
    control(id).publish(null);
  }

  @Transactional
  public void invalidate(Long id) {
    lock(id);
    var c = control(id);
    if (c.getActiveJobId() != null)
      jobs.findById(c.getActiveJobId()).ifPresent(j -> j.cancel(Instant.now()));
    c.invalidate();
  }

  @Transactional(readOnly = true)
  public boolean hasPublishedSummary(Long id) {
    return controls.findById(id).map(SummaryControl::getPublishedVersionId).isPresent();
  }

  @Transactional(readOnly = true)
  public Object publicSummary(Long id) {
    worships
        .findById(id)
        .filter(w -> w.getDeletedAt() == null && w.getStatus() == WorshipStatus.PUBLISHED)
        .orElseThrow(() -> new CustomException(ErrorCode.WORSHIP_NOT_FOUND));
    var c = controls.findById(id);
    SummaryVersion v =
        c.map(SummaryControl::getPublishedVersionId).flatMap(versions::findById).orElse(null);
    if (v == null) return Map.of("worshipId", id, "status", "UNAVAILABLE");
    var result = new LinkedHashMap<String, Object>();
    result.put("worshipId", id);
    result.put("status", "PUBLISHED");
    result.put("versionId", v.getId());
    result.put("sermonSummary", v.getSermonSummary());
    result.put("youtubeTitle", v.getYoutubeTitle());
    result.put("sermonTitle", v.getSermonTitle());
    result.put("verseReference", v.getVerseReference());
    result.put("preacherName", v.getPreacherName());
    result.put("worshipDate", v.getWorshipDate());
    result.put("dateSource", v.getDateSource());
    result.put("content", v.getWeeklyContent() == null ? null : json.parse(v.getWeeklyContent()));
    result.put(
        "cardnewsUrl",
        v.getCardnewsDocId() == null ? null : "/api/v1/worships/" + id + "/summary/cardnews");
    result.put(
        "cardnewsBulletUrl",
        v.getCardnewsDocId() == null
            ? null
            : "/api/v1/worships/" + id + "/summary/cardnews?variant=bullet");
    result.put(
        "cardnewsProseUrl",
        v.getCardnewsDocId() == null
            ? null
            : "/api/v1/worships/" + id + "/summary/cardnews?variant=prose");
    result.put("prayerSummary", v.getPrayerSummary());
    result.put(
        "prayerTopics", v.getPrayerTopics() == null ? null : json.parse(v.getPrayerTopics()));
    result.put("startMs", v.getStartMs());
    result.put("endMs", v.getEndMs());
    return result;
  }

  @Transactional(readOnly = true)
  public Object administration(Long id, int page, int size) {
    if (page < 0 || size < 1 || size > 100) throw new CustomException(ErrorCode.INVALID_INPUT);
    worships
        .findById(id)
        .filter(w -> w.getDeletedAt() == null)
        .orElseThrow(() -> new CustomException(ErrorCode.WORSHIP_NOT_FOUND));
    var result = new LinkedHashMap<String, Object>();
    result.put("control", controls.findById(id).orElse(null));
    result.put(
        "jobs",
        jobs.findByWorshipIdOrderByCreatedAtDesc(id, PageRequest.of(page, size))
            .map(JobView::from));
    result.put(
        "versions", versions.findByWorshipIdOrderByCreatedAtDesc(id, PageRequest.of(page, size)));
    return result;
  }

  public record JobView(
      String id,
      SummaryJob.State state,
      String stage,
      int attempts,
      String errorCode,
      Instant nextRunAt,
      Instant createdAt,
      Instant completedAt) {
    public static JobView from(SummaryJob j) {
      return new JobView(
          j.getId(),
          j.getState(),
          j.getStage(),
          j.getAttempts(),
          j.getErrorCode(),
          j.getNextRunAt(),
          j.getCreatedAt(),
          j.getCompletedAt());
    }
  }
}
