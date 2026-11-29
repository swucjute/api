package com.swucjute.api.domain.worship.dto;

public record WorshipSummaryTriggerRequest(
    String source, String model, Long startMs, Long endMs, Boolean refreshTranscript) {}
