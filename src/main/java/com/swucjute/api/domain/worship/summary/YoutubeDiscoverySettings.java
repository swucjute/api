package com.swucjute.api.domain.worship.summary;

import java.time.*;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.scheduling.support.CronExpression;
import org.springframework.stereotype.Component;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "worship.discovery")
public class YoutubeDiscoverySettings {
  public static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
  private boolean enabled = false;
  private boolean autoPublish = true;
  private String mondayCron = "0 0 6 * * MON";
  private String titlePrefix = "[주뜨청년부 주일예배]";
  private int lookbackDays = 7;
  private int maxPages = 3;
  private int waitHours = 48;

  @jakarta.annotation.PostConstruct
  public void validate() {
    if (titlePrefix.isBlank()
        || lookbackDays < 1
        || lookbackDays > 30
        || maxPages < 1
        || maxPages > 5
        || waitHours < 1
        || waitHours > 168) throw new IllegalArgumentException("Invalid YouTube discovery limits");
    nextSlot(Instant.now());
  }

  public Instant nextSlot(Instant now) {
    var next = CronExpression.parse(mondayCron).next(now.atZone(ZONE));
    if (next == null) throw new IllegalArgumentException("Invalid discovery cron");
    return next.toInstant();
  }

  public boolean morning(Instant now) {
    var local = now.atZone(ZONE);
    return local.getDayOfWeek() == DayOfWeek.MONDAY && local.getHour() < 12;
  }
}
