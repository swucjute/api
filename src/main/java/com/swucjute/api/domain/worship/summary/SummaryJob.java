package com.swucjute.api.domain.worship.summary;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
import lombok.*;

@Entity
@Table(
    name = "worship_summary_jobs",
    indexes = {
      @Index(name = "idx_summary_job_due", columnList = "state,next_run_at"),
      @Index(name = "idx_summary_job_worship", columnList = "worship_id,created_at")
    })
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SummaryJob {
  // Read-only associations mirror database foreign keys; scalar IDs remain the write contract.
  @com.fasterxml.jackson.annotation.JsonIgnore
  @Getter(AccessLevel.NONE)
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(
      name = "worship_id",
      insertable = false,
      updatable = false,
      foreignKey = @ForeignKey(name = "fk_summary_job_worship"))
  private com.swucjute.api.domain.worship.entity.Worship worship;

  public enum State {
    QUEUED,
    PROCESSING,
    RETRY_WAIT,
    DONE,
    FAILED,
    CANCELLED
  }

  @Id
  @Column(length = 36)
  private String id;

  @Column(name = "worship_id", nullable = false)
  private Long worshipId;

  @Column(nullable = false, length = 50)
  private String videoId;

  private long generation;
  private long editorialRevision;

  @Column(nullable = false, length = 100)
  private String model;

  @Column(nullable = false, length = 30)
  private String provider;

  @Column(nullable = false, length = 100)
  private String requestedBy;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private State state;

  @Column(nullable = false, length = 30)
  private String stage;

  private int attempts;

  @Column(name = "next_run_at", nullable = false)
  private Instant nextRunAt;

  private Instant leaseUntil;

  @Column(length = 36)
  private String leaseToken;

  @Column(length = 50)
  private String errorCode;

  @Column(length = 50)
  private String transcriptDocId;

  private Long startMs;
  private Long endMs;
  private long inputTokens;
  private long outputTokens;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  private Instant completedAt;

  public static SummaryJob create(
      Long worshipId,
      String video,
      SummaryControl control,
      String provider,
      String model,
      String actor,
      Long start,
      Long end,
      Instant now,
      String transcript) {
    var j = new SummaryJob();
    j.id = UUID.randomUUID().toString();
    j.worshipId = worshipId;
    j.videoId = video;
    j.generation = control.getGeneration();
    j.editorialRevision = control.getEditorialRevision();
    j.provider = provider;
    j.model = model;
    j.requestedBy = actor;
    j.startMs = start;
    j.endMs = end;
    j.createdAt = now;
    j.nextRunAt = now;
    j.state = State.QUEUED;
    j.stage = "QUEUED";
    j.transcriptDocId = transcript;
    return j;
  }

  public boolean due(Instant now) {
    return ((state == State.QUEUED || state == State.RETRY_WAIT) && !nextRunAt.isAfter(now))
        || (state == State.PROCESSING && !leaseUntil.isAfter(now));
  }

  public boolean owns(String token, Instant now) {
    return state == State.PROCESSING
        && java.util.Objects.equals(leaseToken, token)
        && leaseUntil.isAfter(now);
  }

  public void claim(Instant now, int leaseSeconds) {
    state = State.PROCESSING;
    attempts++;
    leaseToken = UUID.randomUUID().toString();
    leaseUntil = now.plusSeconds(leaseSeconds);
    errorCode = null;
  }

  public void checkpoint(
      String stage, String doc, Instant now, int leaseSeconds, long input, long output) {
    this.stage = stage;
    if (doc != null) transcriptDocId = doc;
    leaseUntil = now.plusSeconds(leaseSeconds);
    inputTokens += input;
    outputTokens += output;
  }

  public void done(Instant now) {
    state = State.DONE;
    stage = "DONE";
    completedAt = now;
    leaseToken = null;
  }

  public void fail(String code, boolean retry, Instant now, int delay) {
    errorCode = code;
    state = retry ? State.RETRY_WAIT : State.FAILED;
    nextRunAt = now.plusSeconds(delay);
    leaseToken = null;
    if (!retry) completedAt = now;
  }

  public void cancel(Instant now) {
    state = State.CANCELLED;
    stage = "CANCELLED";
    completedAt = now;
    leaseToken = null;
  }
}
