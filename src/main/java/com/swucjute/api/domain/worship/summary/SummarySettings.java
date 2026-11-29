package com.swucjute.api.domain.worship.summary;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "worship.summary")
public class SummarySettings {
  @jakarta.annotation.PostConstruct
  public void validate() {
    if (maxAttempts < 1
        || maxAttempts > 20
        || retrySeconds < 1
        || leaseSeconds < 480
        || maxTranscriptChars < 100
        || maxSummaryChars < 100
        || maxCaptionBytes < 100)
      throw new IllegalArgumentException("Invalid summary retry, lease or input limits");
  }

  private boolean workerEnabled = false;
  private boolean scheduleEnabled = false;
  private boolean autoPublish = false;
  private int maxAttempts = 4;
  private int retrySeconds = 900;
  private int leaseSeconds = 600;
  private int maxTranscriptChars = 180000;
  private int maxSummaryChars = 12000;
  private int maxCaptionBytes = 2000000;
  private String provider = "claude";
  private String model = "";
  private String apiKey = "";
  private String channelId = "";
  private String clientId = "";
  private String clientSecret = "";
  private String refreshToken = "";
}
