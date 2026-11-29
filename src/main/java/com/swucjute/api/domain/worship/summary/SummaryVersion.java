package com.swucjute.api.domain.worship.summary;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
import lombok.*;

@Entity
@Table(
    name = "worship_summary_versions",
    indexes = @Index(name = "idx_summary_version_worship", columnList = "worship_id,created_at"),
    uniqueConstraints = @UniqueConstraint(name = "uk_summary_version_job", columnNames = "job_id"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SummaryVersion {
  // Read-only associations mirror database foreign keys; scalar IDs remain the write contract.
  @com.fasterxml.jackson.annotation.JsonIgnore
  @Getter(AccessLevel.NONE)
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(
      name = "worship_id",
      insertable = false,
      updatable = false,
      foreignKey = @ForeignKey(name = "fk_summary_version_worship"))
  private com.swucjute.api.domain.worship.entity.Worship worship;

  @com.fasterxml.jackson.annotation.JsonIgnore
  @Getter(AccessLevel.NONE)
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(
      name = "job_id",
      insertable = false,
      updatable = false,
      foreignKey = @ForeignKey(name = "fk_summary_version_job"))
  private SummaryJob job;

  @Id
  @Column(length = 36)
  private String id;

  @Column(name = "worship_id", nullable = false)
  private Long worshipId;

  private long generation;

  @Column(name = "job_id", length = 36)
  private String jobId;

  @Column(nullable = false, columnDefinition = "text")
  private String sermonSummary;

  @Column(columnDefinition = "text")
  private String prayerSummary;

  @Column(columnDefinition = "text")
  private String prayerTopics;

  @Column(nullable = false, length = 30)
  private String source;

  @Column(length = 100)
  private String model;

  @Column(nullable = false, length = 100)
  private String createdBy;

  @Column(length = 50)
  private String transcriptDocId;

  private Long startMs;
  private Long endMs;

  @Column(nullable = false, length = 30)
  private String promptVersion = "sermon-v3-cardnews";

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  @Column(columnDefinition = "text")
  private String youtubeTitle;

  @Column(columnDefinition = "text")
  private String sermonTitle;

  @Column(columnDefinition = "text")
  private String verseReference;

  @Column(columnDefinition = "text")
  private String preacherName;

  @Column(columnDefinition = "longtext")
  private String weeklyContent;

  @Column(length = 50)
  private String cardnewsDocId;

  private java.time.LocalDate worshipDate;

  @Column(length = 40)
  private String dateSource;

  public void attachContent(String json, String docId) {
    weeklyContent = json;
    cardnewsDocId = docId;
  }

  public void attachMetadata(SermonMetadata metadata) {
    youtubeTitle = metadata.youtubeTitle();
    sermonTitle = metadata.sermonTitle();
    verseReference = metadata.verseReference();
    preacherName = metadata.preacherName();
    worshipDate = metadata.worshipDate();
    dateSource = metadata.dateSource();
  }

  public static SummaryVersion create(
      Long worshipId,
      long generation,
      String job,
      String text,
      String prayer,
      String topics,
      String source,
      String model,
      String actor,
      String doc,
      Long start,
      Long end,
      Instant now) {
    var v = new SummaryVersion();
    v.id = UUID.randomUUID().toString();
    v.worshipId = worshipId;
    v.generation = generation;
    v.jobId = job;
    v.sermonSummary = text;
    v.prayerSummary = prayer;
    v.prayerTopics = topics;
    v.source = source;
    v.model = model;
    v.createdBy = actor;
    v.transcriptDocId = doc;
    v.startMs = start;
    v.endMs = end;
    v.createdAt = now;
    return v;
  }
}
