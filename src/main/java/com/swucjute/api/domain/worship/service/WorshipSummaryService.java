package com.swucjute.api.domain.worship.service;

import com.swucjute.api.domain.worship.dto.*;
import com.swucjute.api.domain.worship.summary.*;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class WorshipSummaryService {
  private final SummaryPipelineService pipeline;

  private String actor() {
    return SecurityContextHolder.getContext().getAuthentication().getName();
  }

  public Object trigger(Long id, WorshipSummaryTriggerRequest request) {
    return SummaryPipelineService.JobView.from(pipeline.enqueue(id, request, actor()));
  }

  public Object getSummary(Long id) {
    return pipeline.publicSummary(id);
  }

  public Object updateSummary(Long id, WorshipSummaryUpdateRequest request) {
    return pipeline.manual(id, request, actor());
  }

  public Object deleteSummary(Long id) {
    pipeline.hide(id);
    return null;
  }
}
