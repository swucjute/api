package com.swucjute.api.domain.worship.summary;

import com.swucjute.api.domain.worship.document.repository.SummaryTranscriptRepository;
import com.swucjute.api.domain.worship.service.WorshipService;
import com.swucjute.api.domain.worship.summary.repository.*;
import com.swucjute.api.global.common.ApiResponse;
import com.swucjute.api.global.exception.*;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admin/worships")
@PreAuthorize("@worshipAccess.canManage(authentication)")
@RequiredArgsConstructor
public class SummaryAdminController {
  private final SummaryPipelineService pipeline;
  private final WorshipService worships;
  private final SummaryTranscriptRepository transcripts;
  private final SummaryVersionRepository versions;
  private final com.swucjute.api.domain.worship.summary.repository.SummaryJobRepository jobs;

  @GetMapping("/{id}")
  public ApiResponse<com.swucjute.api.domain.worship.dto.WorshipDetailResponse> worship(
      @PathVariable Long id) {
    return ApiResponse.success(worships.getAdminWorship(id));
  }

  @GetMapping("/{id}/summary")
  public ApiResponse<SummaryAdministrationResponse> detail(
      @PathVariable Long id,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size) {
    return ApiResponse.success(pipeline.administration(id, page, size));
  }

  @DeleteMapping("/{id}/summary/jobs/{jobId}")
  public ApiResponse<SummaryPipelineService.JobView> cancel(
      @PathVariable Long id, @PathVariable String jobId) {
    return ApiResponse.success(pipeline.cancel(id, jobId));
  }

  @GetMapping("/{id}/summary/jobs/{jobId}/transcript")
  public ApiResponse<SummaryTranscript> jobTranscript(
      @PathVariable Long id, @PathVariable String jobId) {
    worships.getAdminWorship(id);
    var job =
        jobs.findById(jobId)
            .filter(j -> j.getWorshipId().equals(id) && j.getTranscriptDocId() != null)
            .orElseThrow(() -> new CustomException(ErrorCode.NOT_FOUND));
    return ApiResponse.success(
        transcripts
            .findById(job.getTranscriptDocId())
            .filter(t -> t.worshipId().equals(id))
            .orElseThrow(() -> new CustomException(ErrorCode.NOT_FOUND)));
  }

  public record PublicationRequest(String versionId) {}

  @PutMapping("/{id}/summary/publication")
  public ApiResponse<SummaryVersion> publish(
      @PathVariable Long id, @RequestBody PublicationRequest request) {
    if (request.versionId() == null) throw new CustomException(ErrorCode.INVALID_INPUT);
    return ApiResponse.success(pipeline.publish(id, request.versionId()));
  }

  @GetMapping("/{id}/summary/versions/{versionId}/transcript")
  public ApiResponse<SummaryTranscript> transcript(
      @PathVariable Long id, @PathVariable String versionId) {
    worships.getAdminWorship(id);
    var version =
        versions
            .findById(versionId)
            .filter(v -> v.getWorshipId().equals(id) && v.getTranscriptDocId() != null)
            .orElseThrow(() -> new CustomException(ErrorCode.SUMMARY_NOT_FOUND));
    return ApiResponse.success(
        transcripts
            .findById(version.getTranscriptDocId())
            .filter(t -> t.worshipId().equals(id))
            .orElseThrow(() -> new CustomException(ErrorCode.SUMMARY_NOT_FOUND)));
  }
}
