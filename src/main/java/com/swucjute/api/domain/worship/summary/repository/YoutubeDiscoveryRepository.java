package com.swucjute.api.domain.worship.summary.repository;

import com.swucjute.api.domain.worship.summary.YoutubeDiscovery;
import java.util.List;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;

public interface YoutubeDiscoveryRepository extends JpaRepository<YoutubeDiscovery, String> {
  List<YoutubeDiscovery> findByStateOrderByFirstSeenAtAsc(
      YoutubeDiscovery.State state, Pageable page);

  boolean existsByState(YoutubeDiscovery.State state);

  Page<YoutubeDiscovery> findAllByOrderByFirstSeenAtDesc(Pageable page);
}
