package com.swucjute.api.domain.worship.summary;

import com.swucjute.api.domain.worship.summary.repository.YoutubeDiscoveryStateRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SummaryDatabaseInitializationService {
  private final YoutubeDiscoveryStateRepository states;

  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void initialize() {
    // Insert only: neither repeated nor concurrent startup may reset existing state.
    states.insertInitialState();
  }

  @Transactional(readOnly = true, propagation = Propagation.REQUIRES_NEW)
  public boolean initialized() {
    return states.existsById(1L);
  }
}
