# DB 스키마 관리 (Flyway)

2026-11-30부터 MariaDB 스키마는 **Flyway**가 관리합니다. Hibernate는 `ddl-auto=validate`로 엔티티와 스키마가 맞는지 **검증만** 합니다(local·dev·prod 공통). MongoDB는 대상이 아닙니다.

- 마이그레이션 위치: `src/main/resources/db/migration`
- `V1__baseline.sql`: 2026-11-30 develop 엔티티 기준 전체 스키마

## 엔티티를 바꿀 때 (팀원 규칙)

1. 엔티티를 수정합니다.
2. **같은 PR에 `V{다음번호}__설명.sql`을 추가**합니다. 예: `V2__add_platform_capacity.sql`
   - 이미 머지된 V 파일은 **절대 고치지 않습니다**(체크섬이 달라져 서버가 뜨지 않습니다).
   - 데이터 이관이 필요하면 같은 파일에 `UPDATE`를 함께 씁니다.
3. 로컬 서버를 띄우면 Flyway가 자동 적용합니다.
4. 빠뜨리면 **CI의 `FlywayMigrationTest`가 실패**합니다. CI가 실제 MariaDB에 마이그레이션을 적용하고 엔티티와 대조합니다.
   - 예: `Schema-validation: missing column [...] in table [...]`

로컬에서 같은 검사를 하려면 빈 DB를 하나 만들고 다음을 실행합니다.
```sh
FLYWAY_IT_DB_URL=jdbc:mariadb://localhost:13306/빈DB이름 FLYWAY_IT_DB_USER=... FLYWAY_IT_DB_PASSWORD=... \
  ./mvnw test -Dtest=FlywayMigrationTest
```

## 기존 DB를 Flyway로 옮기기 (한 번만)

이력 테이블(`flyway_schema_history`)이 없는 DB에서는 서버가 **일부러 시작을 거부**합니다(`Found non-empty schema(s) ... but no schema history table`). DB가 V1과 같은 상태인지 확인한 뒤 아래 중 하나를 고릅니다.

### A. 데이터를 버려도 되는 DB (로컬, 아직 실제 사용자 없는 dev) — 권장
DB를 비우고(`DROP DATABASE` 후 `CREATE DATABASE`) 서버를 띄우면 Flyway가 V1부터 만듭니다.

### B. 데이터를 보존해야 하는 DB
1. 백업합니다. MariaDB의 DDL은 롤백되지 않습니다.
2. 아래 "Flyway 이전 수동 스크립트" 중 **아직 적용하지 않은 것**을 순서대로 적용해서 V1 상태로 맞춥니다.
3. **딱 한 번만** baseline 옵션으로 서버를 띄웁니다. 그러면 현재 DB를 V1로 표시합니다.
   ```sh
   SPRING_FLYWAY_BASELINE_ON_MIGRATE=true  # 이 실행에만 환경변수로. 설정 파일에 넣지 않는다
   ```
4. Hibernate 검증(validate)이 통과하면 완료입니다. 실패하면 메시지에 나온 컬럼·테이블을 맞춥니다.

> ⚠️ **dev 서버 DB**는 2026-09-05(#11) 이후 배포가 실패해서 그 시점 스키마일 가능성이 큽니다. 테스트 데이터라면 **A(초기화)** 가 가장 안전합니다. 보존해야 하면 B를 따르되, 2번에서 아래 스크립트를 모두 확인해야 합니다.

## Flyway 이전 수동 스크립트 (V1 이전, 기록용)

V1에 이미 반영된 변경입니다. **새 DB에는 실행하지 않습니다.** 기존 DB를 B 방식으로 옮길 때만 순서대로 참고합니다.

1. `worship-summary-pipeline.sql` → 2. `worship-summary-metadata.sql` → 3. `youtube-worship-discovery.sql` → 4. `worship-summary-cardnews.sql`
5. `church-registration-requests.sql`
6. `platform-activity-normalize.sql`

`ddl-auto=update`로 이미 생긴 테이블은 CREATE를 건너뜁니다. 대신 데이터 이관(UPDATE, RENAME)은 확인해야 합니다.
