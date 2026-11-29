package com.swucjute.api.domain.worship.summary.repository;

import com.swucjute.api.domain.worship.summary.YoutubeDiscoveryState;
import java.util.Optional;
import org.springframework.data.jpa.repository.*;

public interface YoutubeDiscoveryStateRepository
    extends JpaRepository<YoutubeDiscoveryState, Long> {
  @Modifying
  @Query(
      value =
          "INSERT INTO youtube_discovery_state (id, requested) SELECT 1, false WHERE NOT EXISTS (SELECT 1 FROM youtube_discovery_state WHERE id = 1)",
      nativeQuery = true)
  int insertInitialState();

  @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
  @Query("select s from YoutubeDiscoveryState s where s.id=1")
  Optional<YoutubeDiscoveryState> lock();
}
