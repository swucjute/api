package com.swucjute.api.domain.worship.summary;

import com.swucjute.api.domain.worship.document.repository.SummaryTranscriptRepository;
import com.swucjute.api.domain.worship.repository.WorshipRepository;
import com.swucjute.api.domain.worship.summary.repository.*;
import java.time.Instant;
import java.util.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.*;
import org.springframework.stereotype.Component;

@Component
@EnableScheduling
@RequiredArgsConstructor
@Slf4j
public class SummaryWorker {
  private final SummarySettings settings;
  private final SummaryJobRepository jobs;
  private final SummaryPipelineService service;
  private final SummaryTranscriptRepository transcripts;
  private final YoutubeCaptions captions;
  private final SummaryAi ai;
  private final WorshipRepository worships;
  private final CardnewsRenderer renderer;
  private final com.swucjute.api.domain.worship.document.repository.SummaryCardnewsRepository
      cardnews;

  @Scheduled(fixedDelayString = "${worship.summary.poll-ms:5000}")
  public void poll() {
    if (!settings.isWorkerEnabled()) return;
    for (var candidate : jobs.findDue(Instant.now(), PageRequest.of(0, 10))) {
      var j = service.claim(candidate.getId());
      if (j != null) process(j);
    }
  }

  public void process(SummaryJob j) {
    String token = j.getLeaseToken();
    try {
      service.checkpoint(j.getId(), token, "CAPTIONS", null, 0, 0);
      SummaryTranscript doc =
          j.getTranscriptDocId() == null
              ? null
              : transcripts.findById(j.getTranscriptDocId()).orElse(null);
      if (doc != null
          && (!doc.worshipId().equals(j.getWorshipId()) || !doc.videoId().equals(j.getVideoId())))
        throw new PipelineFailure("TRANSCRIPT_MISMATCH", false);
      if (doc == null
          || doc.transcript().metadata() == null
          || doc.transcript().metadata().worshipDate() == null) {
        doc =
            transcripts.save(
                SummaryTranscript.create(
                    j.getWorshipId(),
                    j.getVideoId(),
                    captions.download(j.getVideoId()),
                    null,
                    null));
        service.checkpoint(j.getId(), token, "SELECTING", doc.id(), 0, 0);
      }
      // Only reuse a selected range within the same job retry. A new job may override times.
      if (doc.startId() == null
          || doc.scope() == null
          || !j.getId().equals(doc.selectedForJobId())) {
        service.checkpoint(j.getId(), token, "SELECTING", doc.id(), 0, 0);
        var selection = ai.select(doc.transcript(), j.getModel());
        int start = selection.startId(), end = selection.endId();
        long input = selection.inputTokens(), output = selection.outputTokens();
        SermonScope scope = selection.scope();
        if (j.getStartMs() != null) {
          var range = doc.transcript().extractTime(j.getStartMs(), j.getEndMs());
          start = range.get(0).id();
          end = range.get(range.size() - 1).id();
          // Admin bounds override the outer interval. Prayer/song classification still needs AI.
          scope =
              new SermonScope(
                  start,
                  end,
                  scope.sermonStartId(),
                  scope.sermonEndId(),
                  scope.gapStartId(),
                  scope.gapEndId(),
                  scope.prayerStartId(),
                  scope.prayerEndId());
        }
        doc.transcript().extract(start, end);
        doc =
            transcripts.save(
                SummaryTranscript.create(
                        j.getWorshipId(), j.getVideoId(), doc.transcript(), start, end, j.getId())
                    .withScope(scope));
        service.checkpoint(j.getId(), token, "SUMMARIZING", doc.id(), input, output);
      }
      service.checkpoint(j.getId(), token, "SUMMARIZING", doc.id(), 0, 0);
      var result = ai.compose(doc, j.getModel());
      SummaryCardnews artifact = null;
      if (result.content() != null) {
        result.content().validate(doc);
        service.checkpoint(j.getId(), token, "RENDERING", doc.id(), 0, 0);
        artifact =
            cardnews.save(
                SummaryCardnews.create(
                    j.getWorshipId(),
                    j.getId(),
                    renderer.render(result.content(), doc.transcript().metadata()),
                    doc));
      }
      service.complete(j.getId(), token, result, doc, artifact);
    } catch (PipelineFailure e) {
      service.fail(j.getId(), token, e);
      log.warn("Summary job {}: {}", j.getId(), e.getCode());
    } catch (Exception e) {
      service.fail(j.getId(), token, new PipelineFailure("STORAGE_OR_INTERNAL_ERROR", true));
      log.warn("Summary job {}: internal failure ({})", j.getId(), e.getClass().getSimpleName());
    }
  }

  @Scheduled(cron = "${worship.summary.cron:0 0 6 * * MON}", zone = "Asia/Seoul")
  public void schedule() {
    if (!settings.isScheduleEnabled() || !settings.isWorkerEnabled()) return;
    Long after = 0L;
    while (true) {
      var ids = worships.findSummaryCandidates(after, PageRequest.of(0, 100));
      if (ids.isEmpty()) return;
      for (Long id : ids) {
        try {
          service.enqueueScheduled(id);
        } catch (Exception e) {
          log.warn("Scheduled summary {} was not queued ({})", id, e.getClass().getSimpleName());
        }
        after = id;
      }
    }
  }
}
