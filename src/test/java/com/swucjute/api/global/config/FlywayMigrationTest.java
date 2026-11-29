package com.swucjute.api.global.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * 실제 MariaDB에 Flyway 마이그레이션을 처음부터 적용하고, Hibernate {@code ddl-auto=validate}로 엔티티와 스키마가 일치하는지 확인한다.
 * 엔티티를 바꾸고 V{n}__*.sql 마이그레이션을 빠뜨리면 여기서 실패한다.
 *
 * <p>MariaDB가 필요하므로 {@code FLYWAY_IT_DB_URL}이 있을 때만 실행한다(CI는 MariaDB 서비스로 설정). 로컬: {@code
 * FLYWAY_IT_DB_URL=jdbc:mariadb://localhost:13306/빈DB FLYWAY_IT_DB_USER=.. FLYWAY_IT_DB_PASSWORD=..
 * ./mvnw test -Dtest=FlywayMigrationTest}
 */
@SpringBootTest
@ActiveProfiles("test")
@EnabledIfEnvironmentVariable(named = "FLYWAY_IT_DB_URL", matches = ".+")
class FlywayMigrationTest {

  @Autowired Flyway flyway;

  @DynamicPropertySource
  static void mariadb(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", () -> System.getenv("FLYWAY_IT_DB_URL"));
    registry.add("spring.datasource.username", () -> System.getenv("FLYWAY_IT_DB_USER"));
    registry.add("spring.datasource.password", () -> System.getenv("FLYWAY_IT_DB_PASSWORD"));
    registry.add("spring.datasource.driver-class-name", () -> "org.mariadb.jdbc.Driver");
    registry.add("spring.flyway.enabled", () -> "true");
    registry.add("spring.flyway.clean-disabled", () -> "false");
    registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
  }

  @Test
  void migrationsMatchEntities() {
    // 컨텍스트가 떴다 = 마이그레이션 적용 + 엔티티 검증(validate) 통과
    var info = flyway.info();
    assertThat(info.pending()).isEmpty();
    assertThat(info.applied()).isNotEmpty().allMatch(m -> m.getState().isApplied());
  }
}
