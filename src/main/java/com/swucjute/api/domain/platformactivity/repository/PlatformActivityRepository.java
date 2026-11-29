package com.swucjute.api.domain.platformactivity.repository;

import com.swucjute.api.domain.platformactivity.entity.PlatformActivity;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PlatformActivityRepository extends JpaRepository<PlatformActivity, Long> {

  @EntityGraph(attributePaths = "platform")
  Page<PlatformActivity> findByDeleteYn(String deleteYn, Pageable pageable);

  @EntityGraph(attributePaths = "platform")
  Page<PlatformActivity> findByPlatformIdAndDeleteYn(
      Long platformId, String deleteYn, Pageable pageable);

  Optional<PlatformActivity> findByIdAndDeleteYn(Long id, String deleteYn);

  Optional<PlatformActivity> findByIdAndUserIdAndDeleteYn(Long id, Long userId, String deleteYn);
}
