package com.swucjute.api.domain.worship.summary;

import jakarta.persistence.*;
import java.time.*;
import lombok.*;

@Entity
@Table(
    name = "youtube_discoveries",
    indexes = @Index(name = "idx_youtube_discovery_state", columnList = "state,first_seen_at"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class YoutubeDiscovery {
  // Read-only associations mirror database foreign keys; scalar IDs remain the write contract.
  @com.fasterxml.jackson.annotation.JsonIgnore
  @Getter(AccessLevel.NONE)
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(
      name = "worship_id",
      insertable = false,
      updatable = false,
      foreignKey = @ForeignKey(name = "fk_youtube_discovery_worship"))
  private com.swucjute.api.domain.worship.entity.Worship worship;

  public enum State {
    WAITING,
    IMPORTED,
    SKIPPED,
    REVIEW_REQUIRED
  }

  @Id
  @Column(length = 11)
  @com.swucjute.api.global.config.CaseSensitiveVideoId
  private String videoId;

  @Column(nullable = false, length = 50)
  private String channelId;

  @Column(nullable = false, columnDefinition = "text")
  private String youtubeTitle;

  @Column(nullable = false)
  private Instant worshipAt;

  @Column(nullable = false)
  private Instant publishedAt;

  @Column(nullable = false)
  private Instant firstSeenAt;

  @Column(nullable = false)
  private Instant lastCheckedAt;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 30)
  private State state;

  @Column(length = 80)
  private String reason;

  @Column(name = "worship_id")
  private Long worshipId;

  private int checks;

  public YoutubeDiscovery(YoutubeUploads.Video video, String channel, Instant now) {
    videoId = video.id();
    channelId = channel;
    firstSeenAt = now;
    state = State.WAITING;
    update(video, now);
  }

  public void update(YoutubeUploads.Video video, Instant now) {
    youtubeTitle = video.title();
    worshipAt = video.worshipAt();
    publishedAt = video.publishedAt();
    lastCheckedAt = now;
  }

  public void checked(String reason, Instant now) {
    this.reason = reason;
    lastCheckedAt = now;
    checks++;
  }

  public void finish(State state, String reason, Long worshipId, Instant now) {
    this.state = state;
    this.worshipId = worshipId;
    checked(reason, now);
  }

  public void retry(Instant now) {
    if (state == State.REVIEW_REQUIRED) {
      state = State.WAITING;
      firstSeenAt = now;
      reason = null;
    }
  }
}
