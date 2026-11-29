package com.swucjute.api.domain.worship.summary;

import lombok.Getter;

@Getter
public class PipelineFailure extends RuntimeException {
  private final String code;
  private final boolean retryable;

  public PipelineFailure(String code, boolean retryable) {
    super(code);
    this.code = code;
    this.retryable = retryable;
  }
}
