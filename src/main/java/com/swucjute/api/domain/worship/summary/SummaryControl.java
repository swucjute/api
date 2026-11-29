package com.swucjute.api.domain.worship.summary;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "worship_summary_controls")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SummaryControl {
  // Read-only associations mirror database foreign keys; scalar IDs remain the write contract.
  @com.fasterxml.jackson.annotation.JsonIgnore
  @Getter(AccessLevel.NONE)
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(
      name = "worship_id",
      insertable = false,
      updatable = false,
      foreignKey = @ForeignKey(name = "fk_summary_control_worship"))
  private com.swucjute.api.domain.worship.entity.Worship worship;

  @com.fasterxml.jackson.annotation.JsonIgnore
  @Getter(AccessLevel.NONE)
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(
      name = "active_job_id",
      insertable = false,
      updatable = false,
      foreignKey = @ForeignKey(name = "fk_summary_control_job"))
  private SummaryJob activeJob;

  @com.fasterxml.jackson.annotation.JsonIgnore
  @Getter(AccessLevel.NONE)
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(
      name = "published_version_id",
      insertable = false,
      updatable = false,
      foreignKey = @ForeignKey(name = "fk_summary_control_version"))
  private SummaryVersion publishedVersion;

  @Id
  @Column(name = "worship_id")
  private Long worshipId;

  @Column(name = "active_job_id", length = 36)
  private String activeJobId;

  @Column(name = "published_version_id", length = 36)
  private String publishedVersionId;

  private long generation;
  private long editorialRevision;

  public SummaryControl(Long worshipId) {
    this.worshipId = worshipId;
  }

  public void activate(String id) {
    activeJobId = id;
  }

  public void release(String id) {
    if (java.util.Objects.equals(activeJobId, id)) activeJobId = null;
  }

  public void publish(String id) {
    publishedVersionId = id;
    editorialRevision++;
  }

  public void edited() {
    editorialRevision++;
  }

  public void invalidate() {
    generation++;
    editorialRevision++;
    activeJobId = null;
    publishedVersionId = null;
  }
}
