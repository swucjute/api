package com.swucjute.api.domain.worship.summary;

import com.swucjute.api.domain.worship.document.repository.SummaryCardnewsRepository;
import com.swucjute.api.domain.worship.entity.WorshipStatus;
import com.swucjute.api.domain.worship.repository.WorshipRepository;
import com.swucjute.api.domain.worship.summary.repository.*;
import com.swucjute.api.global.exception.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SummaryCardnewsService {
  private final WorshipRepository worships;
  private final SummaryControlRepository controls;
  private final SummaryVersionRepository versions;
  private final SummaryCardnewsRepository artifacts;

  @Transactional(readOnly = true)
  public SummaryCardnews published(Long id) {
    worships
        .findById(id)
        .filter(w -> w.getStatus() == WorshipStatus.PUBLISHED && w.getDeletedAt() == null)
        .orElseThrow(() -> new CustomException(ErrorCode.WORSHIP_NOT_FOUND));
    var version =
        controls
            .findById(id)
            .map(SummaryControl::getPublishedVersionId)
            .orElseThrow(() -> new CustomException(ErrorCode.SUMMARY_NOT_FOUND));
    return version(id, version);
  }

  @Transactional(readOnly = true)
  public SummaryCardnews version(Long id, String versionId) {
    worships
        .findById(id)
        .filter(w -> w.getDeletedAt() == null)
        .orElseThrow(() -> new CustomException(ErrorCode.WORSHIP_NOT_FOUND));
    var version =
        versions
            .findById(versionId)
            .filter(v -> v.getWorshipId().equals(id) && v.getCardnewsDocId() != null)
            .orElseThrow(() -> new CustomException(ErrorCode.SUMMARY_NOT_FOUND));
    return artifacts
        .findById(version.getCardnewsDocId())
        .filter(a -> a.worshipId().equals(id) && a.jobId().equals(version.getJobId()))
        .orElseThrow(() -> new CustomException(ErrorCode.SUMMARY_NOT_FOUND));
  }
}
