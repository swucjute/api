package com.swucjute.api.domain.worship.summary;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.swucjute.api.domain.member.entity.*;
import com.swucjute.api.domain.member.repository.MemberRepository;
import com.swucjute.api.domain.role.entity.BuiltInRole;
import com.swucjute.api.domain.role.repository.RoleAssignmentRepository;
import com.swucjute.api.domain.role.repository.RoleRepository;
import com.swucjute.api.domain.worship.document.repository.SummaryTranscriptRepository;
import com.swucjute.api.domain.worship.dto.*;
import com.swucjute.api.domain.worship.entity.*;
import com.swucjute.api.domain.worship.repository.*;
import com.swucjute.api.domain.worship.summary.repository.*;
import com.swucjute.api.global.exception.CustomException;
import com.swucjute.api.support.RoleTestSupport;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
class SummaryPipelineIntegrationTest {
  @Autowired com.swucjute.api.global.security.JwtTokenProvider jwt;
  @Autowired RoleRepository roles;
  @Autowired RoleAssignmentRepository roleAssignments;
  @Autowired SummaryPipelineService service;
  @Autowired SummaryWorker worker;
  @Autowired WorshipRepository worships;
  @Autowired SummaryJobRepository jobs;
  @Autowired SummaryVersionRepository versions;
  @Autowired SummaryControlRepository controls;
  @Autowired SummarySettings settings;
  @Autowired MemberRepository members;
  @Autowired MockMvc mvc;
  @MockitoBean SummaryTranscriptRepository transcripts;
  @MockitoBean YoutubeCaptions captions;
  @MockitoBean SummaryAi ai;

  @MockitoBean
  com.swucjute.api.domain.worship.document.repository.SummaryCardnewsRepository cardnews;

  @Autowired YoutubeDiscoveryService discoveryService;
  @Autowired YoutubeDiscoveryRepository discoveries;
  @Autowired YoutubeDiscoveryStateRepository discoveryStates;
  @Autowired YoutubeDiscoverySettings discoverySettings;
  @Autowired com.swucjute.api.domain.worship.service.WorshipService worshipService;
  @MockitoBean YoutubeUploads uploads;
  @Autowired SummaryDatabaseInitializer databaseInitializer;
  @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;
  Long worshipId;

  @BeforeEach
  void setup() {
    discoveries.deleteAll();
    discoveryStates.deleteAll();
    var initialDiscoveryState = new YoutubeDiscoveryState();
    initialDiscoveryState.request();
    discoveryStates.save(initialDiscoveryState);
    discoverySettings.setEnabled(false);
    discoverySettings.setAutoPublish(true);
    settings.setWorkerEnabled(false);
    settings.setChannelId("our-channel");
    controls.deleteAll();
    versions.deleteAll();
    jobs.deleteAll();
    worships.deleteAll();
    roleAssignments.deleteAll();
    members.deleteAll();
    settings.setModel("test-model");
    settings.setApiKey("test-only");
    settings.setAutoPublish(false);
    settings.setMaxAttempts(4);
    worshipId = worships.save(worship("abcdefghijk")).getId();
    var cache = new ConcurrentHashMap<String, SummaryTranscript>();
    when(transcripts.save(any()))
        .thenAnswer(
            i -> {
              SummaryTranscript d = i.getArgument(0);
              cache.put(d.id(), d);
              return d;
            });
    when(transcripts.findById(any()))
        .thenAnswer(i -> Optional.ofNullable(cache.get(i.getArgument(0))));
    when(captions.download(any()))
        .thenReturn(
            Transcript.parseSrt("track", "AUTO_CAPTION", TranscriptTest.SRT)
                .withMetadata(
                    SermonMetadata.fromYoutubeTitle(SermonMetadataTest.TITLE)
                        .withDate(java.time.LocalDate.of(2026, 8, 23), "TEST", null)));
    when(ai.compose(any(), any()))
        .thenAnswer(
            i -> {
              SummaryTranscript doc = i.getArgument(0);
              return ai.summarize(
                  doc.selectedCues(), doc.transcript().metadata(), i.getArgument(1));
            });
    when(ai.select(any(), any())).thenReturn(new SummaryAi.Selection(2, 3, 100, 20));
    when(ai.summarize(anyList(), any(SermonMetadata.class), any()))
        .thenReturn(new SummaryAi.Result("원문에 근거한 설교 요약", 80, 40));
  }

  static Worship worship(String video) {
    return Worship.create(
        "설교",
        LocalDateTime.now().minusDays(1),
        "목사",
        null,
        null,
        "https://youtu.be/" + video,
        video,
        WorshipStatus.PUBLISHED);
  }

  static WorshipSaveRequest request(String video) {
    return new WorshipSaveRequest(
        "설교",
        LocalDateTime.now().minusDays(1),
        "목사",
        null,
        null,
        "https://youtu.be/" + video,
        "PUBLISHED",
        null,
        null,
        null);
  }

  SummaryJob runJob() {
    var job = service.enqueue(worshipId, null, "admin");
    var claimed = service.claim(job.getId());
    worker.process(claimed);
    return jobs.findById(job.getId()).orElseThrow();
  }

  SummaryVersion latest() {
    return versions
        .findByWorshipIdOrderByCreatedAtDesc(worshipId, PageRequest.of(0, 1))
        .getContent()
        .get(0);
  }

  @Test
  void createsReviewDraftFromOnlySelectedOriginalAndPublishesExplicitly() throws Exception {
    var job = runJob();
    assertThat(job.getState()).isEqualTo(SummaryJob.State.DONE);
    verify(ai)
        .summarize(
            argThat(c -> c.size() == 2 && c.get(0).id() == 2 && c.get(1).id() == 3),
            eq(
                SermonMetadata.fromYoutubeTitle(SermonMetadataTest.TITLE)
                    .withDate(java.time.LocalDate.of(2026, 8, 23), "TEST", null)),
            eq("test-model"));
    mvc.perform(get("/api/v1/worships/" + worshipId + "/summary"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.status").value("UNAVAILABLE"))
        .andExpect(jsonPath("$.data.sermonSummary").doesNotExist());
    service.publish(worshipId, latest().getId());
    mvc.perform(get("/api/v1/worships/" + worshipId))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.hasSummary").value(true));
    mvc.perform(get("/api/v1/worships/" + worshipId + "/summary"))
        .andExpect(status().isOk())
        .andExpect(
            jsonPath("$.data.sermonSummary")
                .value(org.hamcrest.Matchers.containsString("원문에 근거한 설교 요약")));
    assertThat(job.getInputTokens()).isEqualTo(180);
    assertThat(latest().getYoutubeTitle()).isEqualTo(SermonMetadataTest.TITLE);
    assertThat(latest().getSermonTitle()).isEqualTo("내가 여기 있나이다");
    assertThat(latest().getSermonSummary()).startsWith("# 내가 여기 있나이다\n");
    mvc.perform(get("/api/v1/worships/" + worshipId + "/summary"))
        .andExpect(jsonPath("$.data.sermonTitle").value("내가 여기 있나이다"))
        .andExpect(jsonPath("$.data.verseReference").value("창 22:1~3"));
  }

  @Test
  void rerunFailureKeepsPublishedManualVersionAndReusesTranscript() {
    runJob();
    var manual =
        service.manual(worshipId, new WorshipSummaryUpdateRequest("관리자 교정", null, null), "admin");
    service.publish(worshipId, manual.getId());
    when(ai.summarize(anyList(), any(SermonMetadata.class), any()))
        .thenThrow(new PipelineFailure("AI_HTTP_503", true));
    var second = runJob();
    assertThat(second.getState()).isEqualTo(SummaryJob.State.RETRY_WAIT);
    assertThat(controls.findById(worshipId).orElseThrow().getPublishedVersionId())
        .isEqualTo(manual.getId());
    verify(captions, times(1)).download(any());
  }

  @Test
  void concurrentRequestsCreateOnlyOneActiveJob() throws Exception {
    var pool = Executors.newFixedThreadPool(2);
    var start = new CountDownLatch(1);
    try {
      Callable<Boolean> enqueue =
          () -> {
            start.await();
            try {
              service.enqueue(worshipId, null, "admin");
              return true;
            } catch (CustomException e) {
              return false;
            }
          };
      var a = pool.submit(enqueue);
      var b = pool.submit(enqueue);
      start.countDown();
      assertThat(List.of(a.get(), b.get())).containsExactlyInAnyOrder(true, false);
      assertThat(jobs.count()).isEqualTo(1);
    } finally {
      pool.shutdownNow();
    }
  }

  @Test
  void manualEditsDuringGenerationPreventAutomaticPublication() {
    settings.setAutoPublish(true);
    var j = service.claim(service.enqueue(worshipId, null, "admin").getId());
    service.manual(worshipId, new WorshipSummaryUpdateRequest("교정 초안", null, null), "admin");
    worker.process(j);
    assertThat(jobs.findById(j.getId()).orElseThrow().getState()).isEqualTo(SummaryJob.State.DONE);
    assertThat(controls.findById(worshipId).orElseThrow().getPublishedVersionId()).isNull();
  }

  @Test
  void expiredLeaseCanBeReclaimedAndOldWorkerCannotComplete() {
    var first = service.claim(service.enqueue(worshipId, null, "admin").getId());
    String oldToken = first.getLeaseToken();
    var stored = jobs.findById(first.getId()).orElseThrow();
    ReflectionTestUtils.setField(stored, "leaseUntil", Instant.now().minusSeconds(5));
    jobs.save(stored);
    var second = service.claim(first.getId());
    assertThat(second.getAttempts()).isEqualTo(2);
    assertThat(second.getLeaseToken()).isNotEqualTo(oldToken);
    assertThatThrownBy(() -> service.checkpoint(first.getId(), oldToken, "SUMMARIZING", null, 0, 0))
        .isInstanceOf(PipelineFailure.class);
    worker.process(second);
    assertThat(jobs.findById(first.getId()).orElseThrow().getState())
        .isEqualTo(SummaryJob.State.DONE);
  }

  @Test
  void changingVideoInvalidatesOldJobAndOldVersions() {
    runJob();
    var version = latest();
    service.publish(worshipId, version.getId());
    var j = service.claim(service.enqueue(worshipId, null, "admin").getId());
    service.invalidate(worshipId);
    worker.process(j);
    assertThat(jobs.findById(j.getId()).orElseThrow().getState())
        .isEqualTo(SummaryJob.State.CANCELLED);
    assertThatThrownBy(() -> service.publish(worshipId, version.getId()))
        .isInstanceOf(CustomException.class);
    assertThat(controls.findById(worshipId).orElseThrow().getPublishedVersionId()).isNull();
  }

  @Test
  void captionWaitRetriesAreBoundedAndSchedulerDoesNotRestartExhaustedJobs() {
    settings.setMaxAttempts(1);
    when(captions.download(any())).thenThrow(new PipelineFailure("CAPTION_NOT_FOUND", true));
    var j = runJob();
    assertThat(j.getState()).isEqualTo(SummaryJob.State.FAILED);
    assertThat(j.getErrorCode()).isEqualTo("CAPTION_NOT_FOUND");
    service.enqueueScheduled(worshipId);
    assertThat(jobs.count()).isEqualTo(1);
  }

  @Test
  void scheduleSkipsManualContentAndDuplicateRuns() {
    service.manual(worshipId, new WorshipSummaryUpdateRequest("수동", null, null), "admin");
    service.enqueueScheduled(worshipId);
    assertThat(jobs.count()).isZero();
    var another = worships.save(worship("bcdefghijkl"));
    service.enqueueScheduled(another.getId());
    service.enqueueScheduled(another.getId());
    assertThat(jobs.count()).isEqualTo(1);
  }

  @Test
  void retryUsesCheckpointWithoutRepeatingSuccessfulSelection() {
    when(ai.summarize(anyList(), any(SermonMetadata.class), any()))
        .thenThrow(new PipelineFailure("AI_HTTP_503", true))
        .thenReturn(new SummaryAi.Result("복구된 요약", 50, 20));
    var failed = runJob();
    assertThat(failed.getState()).isEqualTo(SummaryJob.State.RETRY_WAIT);
    ReflectionTestUtils.setField(failed, "nextRunAt", Instant.now().minusSeconds(1));
    jobs.save(failed);
    worker.process(service.claim(failed.getId()));
    verify(ai, times(1)).select(any(), any());
    verify(captions, times(1)).download(any());
    assertThat(jobs.findById(failed.getId()).orElseThrow().getState())
        .isEqualTo(SummaryJob.State.DONE);
  }

  @Test
  void restartedNewJobDoesNotReuseAnotherJobsSelectedRange() {
    runJob();
    clearInvocations(ai);
    var next =
        service.claim(
            service
                .enqueue(
                    worshipId,
                    new WorshipSummaryTriggerRequest(null, null, 0L, 30000L, false),
                    "admin")
                .getId());
    var stored = jobs.findById(next.getId()).orElseThrow();
    ReflectionTestUtils.setField(stored, "leaseUntil", Instant.now().minusSeconds(1));
    jobs.save(stored);
    worker.process(service.claim(next.getId()));
    verify(ai)
        .summarize(
            argThat(c -> c.size() == 3 && c.get(0).id() == 1), any(SermonMetadata.class), any());
    assertThat(latest().getStartMs()).isZero();
  }

  @Test
  void cancelledRunningJobCannotReplacePublication() {
    runJob();
    var version = latest();
    service.publish(worshipId, version.getId());
    var next = service.claim(service.enqueue(worshipId, null, "admin").getId());
    service.cancel(worshipId, next.getId());
    worker.process(next);
    assertThat(jobs.findById(next.getId()).orElseThrow().getState())
        .isEqualTo(SummaryJob.State.CANCELLED);
    assertThat(controls.findById(worshipId).orElseThrow().getPublishedVersionId())
        .isEqualTo(version.getId());
  }

  @Test
  void cardnewsIsStoredWithVersionAndOnlyPublishedVersionIsPublic() throws Exception {
    var fixture = CardnewsTest.document();
    when(captions.download(any())).thenReturn(fixture.transcript());
    when(ai.select(any(), any()))
        .thenReturn(new SummaryAi.Selection(1, 13, 100, 20, fixture.scope()));
    doReturn(
            new SummaryAi.Result(
                CardnewsTest.content().appSummary(), 80, 40, CardnewsTest.content()))
        .when(ai)
        .compose(any(), any());
    var artifacts = new ConcurrentHashMap<String, SummaryCardnews>();
    when(cardnews.save(any()))
        .thenAnswer(
            i -> {
              SummaryCardnews d = i.getArgument(0);
              artifacts.put(d.id(), d);
              return d;
            });
    when(cardnews.findById(any()))
        .thenAnswer(i -> Optional.ofNullable(artifacts.get(i.getArgument(0))));
    assertThat(runJob().getState()).isEqualTo(SummaryJob.State.DONE);
    var version = latest();
    assertThat(version.getWeeklyContent()).contains("appParagraphs");
    assertThat(version.getWorshipDate()).isEqualTo(java.time.LocalDate.of(2026, 8, 23));
    mvc.perform(get("/api/v1/worships/" + worshipId + "/summary/cardnews"))
        .andExpect(status().isNotFound());
    service.publish(worshipId, version.getId());
    mvc.perform(get("/api/v1/worships/" + worshipId + "/summary/cardnews"))
        .andExpect(status().isOk())
        .andExpect(
            org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                .string("X-Content-Type-Options", "nosniff"))
        .andExpect(
            org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                .string(org.hamcrest.Matchers.containsString("6 / 6")));
    mvc.perform(get("/api/v1/worships/" + worshipId + "/summary/cardnews?variant=prose"))
        .andExpect(status().isOk())
        .andExpect(
            org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                .string(org.hamcrest.Matchers.containsString("1 / 1")));
    doThrow(new org.springframework.dao.DataAccessResourceFailureException("test"))
        .when(cardnews)
        .save(any());
    assertThat(runJob().getState()).isEqualTo(SummaryJob.State.RETRY_WAIT);
    assertThat(controls.findById(worshipId).orElseThrow().getPublishedVersionId())
        .isEqualTo(version.getId());
    service.hide(worshipId);
    mvc.perform(get("/api/v1/worships/" + worshipId + "/summary/cardnews"))
        .andExpect(status().isNotFound());
  }

  @Test
  void manualTimesPreserveBoundsAndStillClassifyPrayer() {
    var j =
        service.claim(
            service
                .enqueue(
                    worshipId,
                    new WorshipSummaryTriggerRequest(null, null, 10000L, 30000L, false),
                    "admin")
                .getId());
    worker.process(j);
    verify(ai).select(any(), any());
    assertThat(latest().getStartMs()).isEqualTo(10000);
  }

  @Test
  void onlyCurrentActiveAdminCanMutateAndDraftWorshipIsNotPublic() throws Exception {
    var member = org.springframework.beans.BeanUtils.instantiateClass(Member.class);
    ReflectionTestUtils.setField(member, "providerUserId", "test-admin");
    ReflectionTestUtils.setField(member, "status", MemberStatus.ACTIVE);
    member = members.save(member);
    var grant = RoleTestSupport.grant(roles, roleAssignments, member, BuiltInRole.WORSHIP_MANAGER);
    String id = member.getId().toString();
    mvc.perform(
            post("/api/v1/worships/" + worshipId + "/summary").header("Authorization", bearer(id)))
        .andExpect(status().isAccepted())
        .andExpect(jsonPath("$.status").value(202));
    RoleTestSupport.revoke(roleAssignments, grant); // 예배 담당 회수 → 즉시 권한 상실
    mvc.perform(
            patch("/api/v1/worships/" + worshipId + "/summary")
                .header("Authorization", bearer(id))
                .contentType("application/json")
                .content("{\"sermonSummary\":\"no\"}"))
        .andExpect(status().isForbidden());
    mvc.perform(
            get("/api/v1/admin/worships/" + worshipId + "/summary")
                .header("Authorization", bearer(id)))
        .andExpect(status().isForbidden());
    var w = worships.findById(worshipId).orElseThrow();
    ReflectionTestUtils.setField(w, "status", WorshipStatus.DRAFT);
    worships.save(w);
    mvc.perform(get("/api/v1/worships/" + worshipId + "/summary")).andExpect(status().isNotFound());
    mvc.perform(get("/api/v1/worships"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.totalElements").value(0));
  }

  YoutubeUploads.Video discoveredVideo(boolean finished) {
    return new YoutubeUploads.Video(
        "5fY27QOilNI",
        SermonMetadataTest.TITLE,
        Instant.now().minusSeconds(3600),
        Instant.now().minusSeconds(7200),
        finished,
        finished ? null : "VIDEO_NOT_FINISHED");
  }

  String discoveryClaim() {
    discoverySettings.setEnabled(true);
    return discoveryService.claim();
  }

  @Test
  void discoveryWaitsForLiveAndCaptionsThenPublishesOnlyCompletedSummary() {
    var localSettings = new SummarySettings();
    localSettings.setWorkerEnabled(true);
    localSettings.setChannelId(settings.getChannelId());
    var tick = new YoutubeDiscoveryWorker(localSettings, discoveryService, uploads);
    discoverySettings.setEnabled(true);
    var video = discoveredVideo(false);
    when(uploads.recent(any())).thenReturn(new YoutubeUploads.Batch(List.of(video), false));
    when(uploads.refresh(any(), any())).thenReturn(video);
    tick.poll();
    assertThat(discoveries.findById(video.id()).orElseThrow().getReason())
        .isEqualTo("VIDEO_NOT_FINISHED");
    verify(uploads, never()).hasKoreanCaptions(any());
    assertThat(worships.count()).isEqualTo(1);
    var state = discoveryStates.findById(1L).orElseThrow();
    state.request();
    discoveryStates.save(state);
    when(uploads.refresh(any(), any())).thenReturn(discoveredVideo(true));
    when(uploads.hasKoreanCaptions(any())).thenReturn(false);
    tick.poll();
    assertThat(discoveries.findById(video.id()).orElseThrow().getReason())
        .isEqualTo("CAPTION_NOT_READY");
    assertThat(jobs.count()).isZero();
    state = discoveryStates.findById(1L).orElseThrow();
    state.request();
    discoveryStates.save(state);
    when(uploads.hasKoreanCaptions(any())).thenReturn(true);
    tick.poll();
    var record = discoveries.findById(video.id()).orElseThrow();
    assertThat(record.getState()).isEqualTo(YoutubeDiscovery.State.IMPORTED);
    var w = worships.findById(record.getWorshipId()).orElseThrow();
    assertThat(w.getStatus()).isEqualTo(WorshipStatus.DRAFT);
    assertThat(w.getSermonTitle()).isEqualTo("내가 여기 있나이다");
    var job = jobs.findFirstByWorshipIdOrderByCreatedAtDesc(w.getId()).orElseThrow();
    worker.process(service.claim(job.getId()));
    assertThat(worships.findById(w.getId()).orElseThrow().getStatus())
        .isEqualTo(WorshipStatus.PUBLISHED);
    assertThat(service.publicSummary(w.getId()).sermonSummary()).isNotNull();
    state = discoveryStates.findById(1L).orElseThrow();
    state.request();
    discoveryStates.save(state);
    tick.poll();
    assertThat(jobs.count()).isEqualTo(1);
    assertThat(worships.count()).isEqualTo(2);
  }

  @Test
  void concurrentDiscoveryClaimsAndExpiredScanFenceWrites() throws Exception {
    discoverySettings.setEnabled(true);
    var pool = Executors.newFixedThreadPool(2);
    try {
      var a = pool.submit(() -> discoveryService.claim());
      var b = pool.submit(() -> discoveryService.claim());
      var tokens = java.util.stream.Stream.of(a.get(), b.get()).filter(Objects::nonNull).toList();
      assertThat(tokens).hasSize(1);
      String old = tokens.get(0);
      var state = discoveryStates.findById(1L).orElseThrow();
      ReflectionTestUtils.setField(state, "leaseUntil", Instant.now().minusSeconds(1));
      state.request();
      discoveryStates.save(state);
      String current = discoveryService.claim();
      assertThat(current).isNotNull().isNotEqualTo(old);
      assertThatThrownBy(() -> discoveryService.remember(old, discoveredVideo(true)))
          .isInstanceOf(PipelineFailure.class)
          .hasMessageContaining("STALE_DISCOVERY_SCAN");
      discoveryService.remember(current, discoveredVideo(true));
      assertThat(discoveries.count()).isEqualTo(1);
    } finally {
      pool.shutdownNow();
    }
  }

  @Test
  void discoveryPreservesExistingAndDeletedWorships() {
    var w = worships.findById(worshipId).orElseThrow();
    w.softDelete(LocalDateTime.now());
    worships.save(w);
    var source = discoveredVideo(true);
    var video =
        new YoutubeUploads.Video(
            "abcdefghijk", source.title(), source.publishedAt(), source.worshipAt(), true, null);
    String token = discoveryClaim();
    discoveryService.remember(token, video);
    discoveryService.importReady(token, video);
    assertThat(discoveries.findById(video.id()).orElseThrow().getState())
        .isEqualTo(YoutubeDiscovery.State.SKIPPED);
    assertThat(jobs.count()).isZero();
    assertThat(worships.count()).isEqualTo(1);
  }

  @Test
  void discoveryWaitExpiresAndMalformedTitleNeedsReview() {
    String token = discoveryClaim();
    var video = discoveredVideo(true);
    discoveryService.remember(token, video);
    var d = discoveries.findById(video.id()).orElseThrow();
    ReflectionTestUtils.setField(d, "firstSeenAt", Instant.now().minus(Duration.ofHours(49)));
    discoveries.save(d);
    discoveryService.defer(token, video.id(), "CAPTION_NOT_READY", true);
    assertThat(discoveries.findById(video.id()).orElseThrow().getState())
        .isEqualTo(YoutubeDiscovery.State.REVIEW_REQUIRED);
    var malformed =
        new YoutubeUploads.Video(
            "bcdefghijkl",
            "[주뜨청년부 주일예배] 제목 형식 다름",
            video.publishedAt(),
            video.worshipAt(),
            true,
            null);
    discoveryService.remember(token, malformed);
    discoveryService.importReady(token, malformed);
    assertThat(discoveries.findById(malformed.id()).orElseThrow().getReason())
        .isEqualTo("TITLE_REVIEW_REQUIRED");
    assertThat(jobs.count()).isZero();
  }

  @Test
  void discoveryRollsBackWorshipWhenAiNotConfiguredAndCanRecover() {
    String token = discoveryClaim();
    var video = discoveredVideo(true);
    discoveryService.remember(token, video);
    settings.setApiKey("");
    assertThatThrownBy(() -> discoveryService.importReady(token, video))
        .isInstanceOf(CustomException.class);
    assertThat(worships.count()).isEqualTo(1);
    assertThat(discoveries.findById(video.id()).orElseThrow().getState())
        .isEqualTo(YoutubeDiscovery.State.WAITING);
    settings.setApiKey("test-only");
    discoveryService.importReady(token, video);
    assertThat(jobs.count()).isEqualTo(1);
  }

  @Test
  void editingDiscoveredWorshipPreventsAutomaticPublication() {
    String token = discoveryClaim();
    var video = discoveredVideo(true);
    discoveryService.remember(token, video);
    discoveryService.importReady(token, video);
    Long id = discoveries.findById(video.id()).orElseThrow().getWorshipId();
    var job = jobs.findFirstByWorshipIdOrderByCreatedAtDesc(id).orElseThrow();
    worshipService.update(
        id,
        new WorshipSaveRequest(
            "관리자 수정",
            LocalDateTime.now().minusDays(1),
            null,
            null,
            null,
            "https://youtu.be/" + video.id(),
            "HIDDEN",
            null,
            null,
            null));
    worker.process(service.claim(job.getId()));
    assertThat(jobs.findById(job.getId()).orElseThrow().getState())
        .isEqualTo(SummaryJob.State.DONE);
    assertThat(worships.findById(id).orElseThrow().getStatus()).isEqualTo(WorshipStatus.HIDDEN);
    assertThat(controls.findById(id).orElseThrow().getPublishedVersionId()).isNull();
  }

  @Test
  void discoveryAdminRequestIsDurableAndUserCannotRequest() throws Exception {
    var admin = org.springframework.beans.BeanUtils.instantiateClass(Member.class);
    ReflectionTestUtils.setField(admin, "providerUserId", "discovery-admin");
    ReflectionTestUtils.setField(admin, "status", MemberStatus.ACTIVE);
    members.save(admin);
    RoleTestSupport.grant(roles, roleAssignments, admin, BuiltInRole.WORSHIP_MANAGER);
    var normalUser = org.springframework.beans.BeanUtils.instantiateClass(Member.class);
    ReflectionTestUtils.setField(normalUser, "providerUserId", "discovery-user");
    ReflectionTestUtils.setField(normalUser, "memberRole", MemberRole.USER);
    ReflectionTestUtils.setField(normalUser, "status", MemberStatus.ACTIVE);
    members.save(normalUser);
    mvc.perform(
            post("/api/v1/admin/worships/discovery")
                .header("Authorization", bearer(normalUser.getId().toString())))
        .andExpect(status().isForbidden());
    settings.setWorkerEnabled(true);
    try {
      mvc.perform(
              post("/api/v1/admin/worships/discovery")
                  .header("Authorization", bearer(admin.getId().toString())))
          .andExpect(status().isAccepted())
          .andExpect(jsonPath("$.data.status").value("QUEUED"));
      mvc.perform(
              get("/api/v1/admin/worships/discovery")
                  .header("Authorization", bearer(admin.getId().toString())))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.data.requested").value(true))
          .andExpect(jsonPath("$.data.leaseToken").doesNotExist());
    } finally {
      settings.setWorkerEnabled(false);
    }
    assertThat(discoveryStates.findById(1L).orElseThrow().isRequested()).isTrue();
  }

  @Test
  void databaseInitializationCreatesOnceAndPreservesStateAcrossConcurrentStartup()
      throws Exception {
    discoveryStates.deleteAll();
    var pool = Executors.newFixedThreadPool(2);
    try {
      var a = pool.submit(() -> databaseInitializer.afterSingletonsInstantiated());
      var b = pool.submit(() -> databaseInitializer.afterSingletonsInstantiated());
      a.get();
      b.get();
    } finally {
      pool.shutdownNow();
    }
    assertThat(discoveryStates.count()).isEqualTo(1);
    var state = discoveryStates.findById(1L).orElseThrow();
    state.request();
    var token = state.claim(Instant.now(), false);
    state.request();
    discoveryStates.save(state);
    databaseInitializer.afterSingletonsInstantiated();
    state = discoveryStates.findById(1L).orElseThrow();
    assertThat(state.getLeaseToken()).isEqualTo(token);
    assertThat(state.isRequested()).isTrue();
  }

  @Test
  void jpaGeneratedDatabaseEnforcesSummaryForeignKeysAndVideoUniqueness() {
    assertThatThrownBy(
            () ->
                jdbc.update(
                    "insert into worship_summary_controls (worship_id,generation,editorial_revision) values (-1,0,0)"))
        .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
    assertThatThrownBy(
            () ->
                jdbc.update(
                    "insert into worship_summary_controls (worship_id,active_job_id,generation,editorial_revision) values (?, 'missing-job',0,0)",
                    worshipId))
        .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
    assertThatThrownBy(() -> worships.saveAndFlush(worship("abcdefghijk")))
        .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
    var length =
        jdbc.queryForObject(
            "select character_maximum_length from information_schema.columns where table_name='worship_summary_controls' and column_name='published_version_id'",
            Long.class);
    assertThat(length).isEqualTo(36L);
  }

  /** 실제 요청과 같이 JWT로 인증한다. 역할·상태는 토큰이 아니라 DB 값으로 판단된다. */
  private String bearer(String memberId) {
    return "Bearer " + jwt.createAccessToken(Long.valueOf(memberId), MemberRole.USER);
  }
}
