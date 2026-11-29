package com.swucjute.api.domain.worship.summary;

import com.swucjute.api.global.common.PageResponse;

/** 관리자용 예배 요약 현황: 게시 제어 상태, 작업 이력, 버전 이력. */
public record SummaryAdministrationResponse(
    SummaryControl control,
    PageResponse<SummaryPipelineService.JobView> jobs,
    PageResponse<SummaryVersion> versions) {}
