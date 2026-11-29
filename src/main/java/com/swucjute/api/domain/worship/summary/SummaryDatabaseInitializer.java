package com.swucjute.api.domain.worship.summary;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

/** Runs after JPA schema initialization and before scheduled workers start. */
@Component
@RequiredArgsConstructor
public class SummaryDatabaseInitializer implements SmartInitializingSingleton {
  private final SummaryDatabaseInitializationService service;

  @Override
  public void afterSingletonsInstantiated() {
    for (int attempt = 0; attempt < 3; attempt++) {
      try {
        service.initialize();
        return;
      } catch (DataIntegrityViolationException e) {
        // Another server inserted the singleton. Check after the failed transaction rolled back.
        if (service.initialized()) return;
        throw e;
      } catch (org.springframework.dao.TransientDataAccessException e) {
        // Concurrent INSERT ... SELECT can deadlock on MariaDB; retry in a fresh transaction.
        if (attempt == 2) throw e;
      }
    }
  }
}
