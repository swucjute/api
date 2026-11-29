package com.swucjute.api.domain.worship.summary;

import jakarta.persistence.*;
import java.time.*;
import java.util.*;
import lombok.*;

@Entity
@Table(name = "youtube_discovery_state")
@Getter
@NoArgsConstructor
public class YoutubeDiscoveryState {
  @Id private Long id = 1L;
  private Instant nextRunAt;
  private Instant lastStartedAt;
  private Instant lastCompletedAt;
  private Instant leaseUntil;

  @Column(length = 36)
  private String leaseToken;

  @Column(length = 80)
  private String lastError;

  private boolean requested;

  public void request() {
    requested = true;
  }

  public void alignSchedule(YoutubeDiscoverySettings settings, Instant now) {
    if (leaseUntil != null && leaseUntil.isAfter(now)) return;
    // Discard old Sunday/recovery reservations and initialize without an immediate scan.
    if (nextRunAt == null
        || !settings.nextSlot(nextRunAt.minusNanos(1)).equals(nextRunAt)
        || (!nextRunAt.isAfter(now) && !settings.morning(now))) nextRunAt = settings.nextSlot(now);
  }

  public String claim(Instant now, boolean enabled) {
    if (leaseUntil != null && leaseUntil.isAfter(now)) return null;
    if (!requested && (!enabled || (nextRunAt != null && nextRunAt.isAfter(now)))) return null;
    requested = false;
    lastStartedAt = now;
    leaseToken = UUID.randomUUID().toString();
    leaseUntil = now.plusSeconds(1800);
    return leaseToken;
  }

  public boolean owns(String token, Instant now) {
    return Objects.equals(leaseToken, token) && leaseUntil != null && leaseUntil.isAfter(now);
  }

  public void renew(Instant now) {
    leaseUntil = now.plusSeconds(1800);
  }

  public void finish(Instant now, Instant next, String error) {
    lastCompletedAt = now;
    nextRunAt = next;
    lastError = error;
    leaseUntil = null;
    leaseToken = null;
  }
}
