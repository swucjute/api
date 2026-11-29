# 설교 요약 운영·연동 가이드

상태: 백엔드 구현. YouTube 자막 다운로드는 실계정 검증 완료. 카드뉴스 HTML 생성 경로와 검증을 구현했다. 실제 실행 결과는 아래 검증 기록을 참고한다. 앱 화면 코드는 이 저장소에 없다.
작업 브랜치: `feat/worship-summary-pipeline`.

## 처리 흐름

1. 관리자가 예배 정보와 우리 채널 영상의 HTTPS URL을 등록한다.
2. POST로 작업을 DB에 접수한다. HTTP/body status 모두 202이며 요청 연결에서 AI를 실행하지 않는다.
3. 워커가 Google refresh token으로 access token을 발급받고 영상의 channelId를 확인한다.
4. 한국어 업로드 자막을 우선하고, 없으면 한국어 ASR 자막을 선택해 공식 API로 SRT를 다운로드한다.
5. 자막 cue별 안정적인 1-based ID와 시작/종료 밀리초를 부여한다. ID는 자연어 문장 번호가 아니라 원문 자막 항목 번호다. 여러 줄 문장·반복 발화는 임의로 삭제하지 않는다.
6. Claude가 봉독 시작~헌금 안내 직전 범위, 봉독 뒤 찬양 제외 범위, 본 설교와 목사님 결단 기도 범위를 원본 ID로 구분한다. 서버가 범위를 검증하고 직접 추출한다. `[음악]`·`[노래]` 등 표기만 있는 블록은 제외하며, SRT 타임코드·원문은 보존하고 번호만 새로 매긴다.
7. 본 설교와 결단 기도를 구분해 Claude에 전달하고 앱 요약·3줄 요약·기도 제목·6장 카드 구성안을 JSON으로 생성한다. 입력 자료 속 지시는 따르지 않는다.
8. 서버가 길이·개수·인용 원문·기도 근거 ID를 검사하고 고정 HTML 템플릿으로 6장과 표지 2종을 만든다. AI가 임의 HTML/스크립트를 생성하지 않는다.
9. HTML/SRT를 MongoDB에 저장한 뒤 JPA 버전에 연결한다. 저장·검증 완료 전에는 게시되지 않는다. 자동 공개 설정이 꺼져 있으면 관리자가 검토 후 게시한다.

`SummaryAi`가 공급자 경계다. 현재 실제 구현은 Claude Messages API이며, GPT/Gemini 자동 대체 호출은 없다. 모델 ID는 서버 `SUMMARY_MODEL` 설정에 한정한다. 모델별 사용 가능 여부와 요약 품질은 실제 계정·대표 자막으로 확인한다.

## 설정과 최초 채널 연결

기존 MariaDB/MongoDB/Redis 실행 환경을 사용한다. 로컬 DB 주소·계정 환경변수는 기존 `application-local.yml`과 infra 로컬 Compose 설정에 맞춘다:
`MYSQL_DATABASE`, `DB_USER`, `DB_PASSWORD`, `MONGO_USER`, `MONGO_PASSWORD` 및 필요한 포트 변수.
Spring Boot가 `.env`를 자동으로 읽는다고 가정하지 말고, 쉘에 export하거나 IDE 실행 환경에 등록한다.

1. Google Cloud 프로젝트에서 YouTube Data API v3를 활성화하고 OAuth 동의 화면을 설정한다.
2. 로컬 연결 도구용 **Desktop app** OAuth 클라이언트를 생성한다. 테스트 모드라면 해당 채널 관리 계정을 테스트 사용자에 추가한다.
3. `.env.summary.example`을 `.env.summary`로 복사하고 Google 클라이언트 ID·시크릿, 채널 ID, Claude 키·모델을 입력한다. 로컬 비밀번호는 16자 이상으로 설정한다.
4. 아래 순서로 실행한다. 동의할 때 채널 영상 편집 권한이 있는 계정을 선택한다.

```sh
source .env.summary
python3 scripts/connect-youtube.py
source .env.youtube
```

도구는 loopback callback, state 검증, PKCE, 5분 제한을 사용한다. refresh token은 소유자만 읽을 수 있는 `.env.youtube` 파일에 기록하며 출력하지 않는다. 기존 파일을 덮어쓰지 않는다. 재연결 시 `YOUTUBE_TOKEN_FILE`에 새 파일 경로를 지정한다. 토큰은 운영 서버의 secret 환경변수로 전달한다. Google OAuth 앱의 테스트 상태·토큰 취소 등에 따라 재연결이 필요할 수 있다.

YouTube API 키는 이 경로에 필요하지 않다. 메타데이터·자막 요청 모두 OAuth를 사용한다. 채널 소유 여부만으로 모든 자막이 반드시 제공되는 것은 아니다. 실제 반환 트랙/권한을 확인하며, 자막이 없으면 제한된 횟수로 재시도한다.

## DB 적용과 실행

기존 DB는 API 쓰기와 워커를 정지하고 아래 마이그레이션을 **각각 한 번, 순서대로** 적용한 뒤 배포한다. 이미 적용한 단계는 건너뛴다.

1. `docs/migrations/worship-summary-pipeline.sql`
2. `docs/migrations/worship-summary-metadata.sql`
3. `docs/migrations/youtube-worship-discovery.sql`
4. `docs/migrations/worship-summary-cardnews.sql`

3번의 중복 영상 ID 사전 조회 결과가 있으면 기존 예배·연관 데이터를 확인하여 먼저 정리한다. 삭제 예배도 같은 영상 ID를 예약하므로 자동 부활하지 않는다. 영상 ID는 대소문자를 구분하며 고유 제약이 수동 등록과 자동 등록의 경합도 막는다. 중복 등록은 409이다.

로컬 참고용 `docs/db/schema-final.sql`은 새 테이블과 제목 메타데이터, 고유 제약, 탐색 상태 초기 행까지 반영했다. **이번에 갱신한 통합 스키마로 빈 DB를 만들면 위 마이그레이션을 다시 실행하지 않는다.** 이 파일은 기존 Git 제외 정책을 유지하며, 공유·배포용 변경은 `docs/migrations/`에 있다. MariaDB의 DDL은 트랜잭션으로 전체 롤백되지 않으므로 사전 백업·단계별 적용 결과 확인이 필요하다. 여기서는 실제 DB에 적용하지 않았다.

기존 `worship_summaries`의 비어 있지 않은 결과는 새 버전으로 이관하고, 기존 DONE만 게시 포인터로 연결한다. 레거시 테이블·로그·원문은 보존한다. 기존 PENDING/PROCESSING 작업은 새 큐로 자동 이관하지 않는다. 전환 시 관리자가 신규 작업을 접수한다.

- `worship_summary_controls`: 예배당 활성 작업·게시 버전·원문 세대·관리자 수정 번호.
- `worship_summary_jobs`: 내구성 있는 큐, 단계, 시도 횟수, 다음 실행 시각, lease, 오류 코드, 토큰 수.
- `worship_summary_versions`: AI/수동 작성 결과의 변경하지 않는 버전. 작업당 결과 하나.
- `youtube_discovery_state`: 단일 탐색 lease, 다음 실행 시각, 관리자 재실행 요청, 마지막 오류. `id=1` 초기 행은 서버 시작 시 자동 생성한다.
- `youtube_discoveries`: 영상 ID별 발견·대기·등록·검토 이력, 원본 제목과 실제 예배 시각, 연결된 예배 ID.
- MongoDB `worship_summary_transcripts`: 전체 cue와 선택 범위를 함께 보존하는 checkpoint 문서. 선택 원문은 cue 범위에서 그대로 재구성한다. 이전 Mongo 컬렉션과 구분한다.

local/dev는 `ddl-auto=update`로 엔티티의 테이블·필드·인덱스·외래 키를 생성/갱신한다. 새 DB에서는 CREATE SQL이나 초기 행 INSERT를 수동으로 실행할 필요가 없다. `SummaryDatabaseInitializer`가 JPA 스키마 초기화 이후, 예약 워커 시작 전에 Repository를 통해 탐색 상태 `id=1`을 자동 준비한다. 기존 예약/lease/관리자 요청을 수정하지 않으며 여러 서버가 동시에 시작해도 초기 행 하나만 유지한다. 테이블 자체가 없거나 DB 접근에 실패하면 시작 오류로 드러난다.

DB 변경은 코드에도 대응한다:

| 저장 구조 | 엔티티/문서 | Repository |
| --- | --- | --- |
| `worship_summary_jobs` | `SummaryJob` | `SummaryJobRepository` |
| `worship_summary_versions` 및 제목 메타데이터 4개 컬럼 | `SummaryVersion` | `SummaryVersionRepository` |
| `worship_summary_controls` | `SummaryControl` | `SummaryControlRepository` |
| `youtube_discoveries` | `YoutubeDiscovery` | `YoutubeDiscoveryRepository` |
| `youtube_discovery_state` | `YoutubeDiscoveryState` | `YoutubeDiscoveryStateRepository` |
| Mongo `worship_summary_transcripts` | `SummaryTranscript` (scope 포함) | `SummaryTranscriptRepository` |
| Mongo `worship_summary_cardnews` | `SummaryCardnews` | `SummaryCardnewsRepository` |

예배·작업·버전 연결 FK는 읽기 전용 JPA 연관관계로 선언하고 기존 ID 기반 저장 계약을 유지한다. 연관 엔티티는 JSON에 노출하지 않는다. `Worship.youtubeVideoId`의 고유 제약과 `SummaryControl`의 UUID 길이 36도 매핑에 반영했다. MariaDB에서 YouTube ID의 대소문자를 구분하도록 두 키 컬럼의 생성 DDL에 `utf8mb4_bin` collation을 적용한다.

`ddl-auto=update`가 기존 중복 데이터, collation 변경, 레거시 요약의 데이터 이관까지 해결하는 것은 아니다. 기존 DB의 이러한 변경과 prod(`validate`) 배포에는 마이그레이션 SQL을 사용한다. SQL로 이미 초기 행을 만든 경우에도 서버 초기화는 그 행을 보존한다. 자동 생성된 테이블에 CREATE 스크립트를 중복 실행하지 않는다.

이 브랜치에는 JWT 로그인 구현이 없다. 다른 인증 브랜치를 임의로 병합하지 않았다. 기능 단독 확인에는 **로컬 전용 Basic 인증**을 사용한다:

```sh
./mvnw spring-boot:run -Dspring-boot.run.profiles=local,summary-local
```

`summary-local`은 dev/prod 프로필에서는 활성화되지 않는다. 운영에서는 로그인 브랜치의 Authentication.name=회원 ID 계약에 연결해야 한다. `WorshipAccess`가 DB의 현재 ACTIVE/ADMIN/미탈퇴 조건을 검사하므로, JWT에 남아 있는 예전 ADMIN 권한만으로는 관리할 수 없다. 별도 권한 정책 초안의 목회자/임원/담당자 권한을 이번 구현에서 임의로 부여하지 않는다.

## API 계약

공개 경로 접두사 `/api/v1/worships`, 관리 경로 `/api/v1/admin/worships`.

| Method | 경로 | 동작 |
| --- | --- | --- |
| POST | `/api/v1/worships` | 관리자 예배 등록, 수동 정보 및 영상 URL 저장 |
| PUT | `/api/v1/worships/{id}` | 관리자 예배 수정, 영상 변경 시 이전 세대 무효화 |
| DELETE | `/api/v1/worships/{id}` | 관리자 soft delete, 진행 작업 취소·공개본 해제 |
| GET | `/api/v1/worships`, `/current`, `/{id}` | 공개 예배 목록·최신·상세. 상세에 게시 요약 포함 |
| POST | `/api/v1/worships/{id}/summary` | 관리자 생성/재실행 접수, 202 |
| GET | `/api/v1/worships/{id}/summary` | 공개된 요약만 조회 |
| PATCH | `/api/v1/worships/{id}/summary` | 관리자 수동 초안 생성. 기존 버전 수정/덮어쓰기 아님 |
| DELETE | `/api/v1/worships/{id}/summary` | 게시 해제. 버전·작업 이력 유지, 진행 작업 취소는 별도 |
| GET | `/api/v1/admin/worships/{id}` | 숨김·초안 예배 상세 조회 |
| GET | `/api/v1/admin/worships/{id}/summary?page=0&size=20` | 관리 상태, 작업 목록, 버전 목록 |
| PUT | `/api/v1/admin/worships/{id}/summary/publication` | 지정 버전 게시/이전 버전으로 되돌리기 |
| DELETE | `/api/v1/admin/worships/{id}/summary/jobs/{jobId}` | 작업 취소. 이미 실행 중인 외부 호출의 비용은 취소하지 못하지만 이후 결과 반영은 차단 |
| GET | `/api/v1/admin/worships/{id}/summary/jobs/{jobId}/transcript` | 분리 실패 후에도 확보된 자막 확인 |
| GET | `/api/v1/admin/worships/{id}/summary/versions/{versionId}/transcript` | AI 버전의 자막 및 선택 범위 확인 |

생성/재실행 요청 body는 생략할 수 있다. 필요 시:

```json
{"startMs":600000,"endMs":2400000,"refreshTranscript":false}
```

시작·종료 시간은 둘 다 입력하거나 둘 다 생략한다. 구간을 입력하면 바깥 시작/끝을 지정한 시간과 겹치는 cue로 고정한다. 내부 봉독 뒤 찬양·설교·결단 기도 분류에는 여전히 AI를 사용한다. 지정 범위가 분류된 설교/기도를 포함하지 않으면 `INVALID_SERMON_RANGE`로 검토 대기한다. 선택 단위는 cue이므로 실제 시작/끝은 cue 경계에 맞춰질 수 있다. 최초 다운로드 뒤에야 영상 자막 범위 검증이 가능하므로 범위 오류는 비동기 작업 실패로 반환한다.

`refreshTranscript=false`는 같은 영상 세대의 최근 checkpoint를 재사용한다. 새 작업에서는 설교 구간을 다시 선택한다. `true`는 자막부터 새로 받는다. 호환 필드 `source`는 AUTO_CAPTION/UPLOADED_CAPTION만 허용하며 최종 소스는 실제 반환 트랙으로 판별한다. `model`을 지정한다면 서버 설정과 같아야 한다.

수동 작성:

```json
{"sermonSummary":"관리자가 작성한 설교 요약","prayerSummary":null,"prayerTopics":[]}
```

게시:

```json
{"versionId":"생성 또는 수동 작성 응답의 버전 ID"}
```

공개 요약 응답 `data`:

```json
{"worshipId":1,"status":"PUBLISHED","versionId":"...","sermonSummary":"...","prayerSummary":null,"prayerTopics":[],"startMs":600000,"endMs":2400000}
```

게시본이 없으면 `{"worshipId":1,"status":"UNAVAILABLE"}`이다. 일반 사용자에게 비공개 초안·실패 상세·모델 정보·원문은 노출하지 않는다. 자동 공개를 켜면 서버 검증을 통과한 결과가 사람의 검토 없이 게시된다. 삭제/숨김 예배는 404이다. 앱은 상세 요약과 `youtubeVideoId`, `startMs`를 이용해 `https://www.youtube.com/watch?v={videoId}&t={floor(startMs/1000)}`로 설교 시점에 연결할 수 있다.

관리자는 작업 ID로 관리 API를 polling한다. 상태는 QUEUED/PROCESSING/RETRY_WAIT/DONE/FAILED/CANCELLED, 단계는 QUEUED/CAPTIONS/SELECTING/SUMMARIZING/DONE/CANCELLED다. 실패 시 stage는 실패가 발생한 단계를 유지한다. 처리 중 요청 중복은 409, AI 설정 누락은 503이다.

## 매주 채널 자동 탐색 → 월요일 앱 노출

`YOUTUBE_DISCOVERY_ENABLED=true`와 `SUMMARY_WORKER_ENABLED=true`를 사용한다. `SUMMARY_SCHEDULE_ENABLED`는 기존 수동 등록 예배용 별도 예약이므로 자동 탐색만 사용할 때는 false로 둔다.

| 설정 | 기본값 | 동작 |
| --- | --- | --- |
| `YOUTUBE_DISCOVERY_MONDAY_CRON` | `0 0 6 * * MON` | 월요일 06시 단일 자동 탐색, Asia/Seoul |
| `YOUTUBE_DISCOVERY_WAIT_HOURS` | 48 | 발견 후 준비 대기 한도 |
| `YOUTUBE_DISCOVERY_LOOKBACK_DAYS` | 7 | 최근 게시 또는 실제 예배 시각 기준 탐색 범위 |
| `YOUTUBE_DISCOVERY_MAX_PAGES` | 3 | 업로드 목록 최대 150개(50개/페이지), 최대 설정 5 |
| `YOUTUBE_DISCOVERY_TITLE_PREFIX` | `[주뜨청년부 주일예배]` | 원본 제목 접두어 일치 |
| `YOUTUBE_DISCOVERY_AUTO_PUBLISH` | true | 새로 자동 등록한 예배의 첫 요약을 검증 후 공개 |

1. 채널 `contentDetails.relatedPlaylists.uploads`를 읽고 페이지별 영상 ID를 `videos.list`로 조회한다. 검색 API/화면 스크래핑은 사용하지 않는다. 채널 ID, 제목 접두어, 공개 영상 여부, 업로드 처리 완료 여부를 확인한다.
2. 일반 업로드는 `publishedAt`, 라이브는 `actualStartTime`을 예배 시각으로 저장한다. 라이브는 `liveBroadcastContent=none`만으로 완료 판정하지 않고 `actualEndTime`도 요구한다. 예약/진행 중 영상은 대기한다. 일반 업로드가 월요일에 게시되면 날짜를 일요일로 임의 보정하지 않으며 관리자가 예배 시각을 수정할 수 있다.
3. 준비된 한국어 자막 트랙이 생길 때까지 대기한다. 대기 중에는 AI 요청·예배 생성이 없다. 기존 수동 등록/삭제 예배가 있으면 SKIPPED로 남기며 수정하지 않는다. 이미 IMPORTED된 영상은 새 작업을 만들지 않는다.
4. 제목에서 설교 제목·성경 구절·설교자를 정확히 추출하여 **DRAFT 예배 + 비동기 요약 작업**을 하나의 DB 트랜잭션으로 등록한다. 제목 형식/길이가 맞지 않으면 REVIEW_REQUIRED이며 임의로 요약 제목을 만들지 않는다.
5. 기존 파이프라인으로 설교 구간 추출 → 요약 → 검증·저장한다. 자동 공개 설정이 켜져 있고 게시본·관리자 개입이 없을 때, 같은 트랜잭션에서 요약과 예배를 PUBLISHED로 전환한다. 앱의 예배 최신/목록/상세 API에 이때 나타난다. 실패한 자동 예배는 DRAFT로 남아 이전 주의 정상 예배가 계속 보인다.

자동 탐색은 **매주 월요일 오전 06시 한 번** 실행한다. 일요일 실행, 30분 보충 탐색, 자막 대기·탐색 오류로 인한 추가 자동 탐색은 없다. 자막이 없거나 탐색에 실패하면 관리자가 탐색 재실행 API로 다시 요청한다. 대기 이력은 보존하고 다음 확인 시 발견 후 48시간 한도 등을 검사한다. 이미 접수된 AI 요약 작업의 제한된 재시도는 유지한다. 월요일 노출은 목표이며 자막 지연/외부 API 실패로 늦어질 수 있다.

최초 활성화 시 다음 월요일 06시를 예약하며 즉시 탐색하지 않는다. 다음 실행 시각과 관리자 요청은 DB에 보존한다. 이전 일요일·보충 탐색 예약은 새 일정으로 자동 정렬한다. 예약을 놓쳤다면 월요일 오전 중 서버 재시작 시 이어가며, 정오 이후에는 다음 월요일로 넘긴다. 관리자 수동 요청은 요일 제한 없이 실행한다. 각 영상은 독립적으로 처리하며 같은 주 여러 예배 영상이 있으면 각각 등록한다. 한 영상 ID는 하나의 예배에만 연결된다. 첫 적용 시 과거 전체를 자동 요약하지 않도록 기간·페이지 제한을 둔다. `SCAN_PAGE_LIMIT`은 최대 페이지 이후 항목을 조회하지 않았다는 경고이며, 그 자체만으로 추가 비용이 드는 반복 탐색을 예약하지 않는다.

탐색에는 30분 lease와 단계 갱신을 사용한다. 여러 서버의 중복 실행과 만료된 워커의 뒤늦은 저장을 차단한다. YouTube/AI 네트워크 요청은 DB 트랜잭션 밖에서 수행한다. 탐색과 요약이 서로 스케줄러를 막지 않도록 스케줄러 풀은 2개 스레드다. 자막 준비 후 실제 요약 작업은 기존 4회 재시도 정책을 따른다.

자동 등록 후 관리자가 예배 수정·요약 수정·숨김·게시를 하면 진행 중인 작업은 자동 공개하지 않는다. 운영자가 검토 후 요약 버전을 게시하고 예배 상태도 PUBLISHED로 바꿀 수 있다. `YOUTUBE_DISCOVERY_AUTO_PUBLISH=false`이면 자동 생성 결과는 DRAFT로만 보관한다. `SUMMARY_AUTO_PUBLISH`는 이 설정과 독립이며 기존 수동 접수 작업에 적용된다.

### 관리자 탐색 API

기존 `WorshipAccess`의 관리자 권한이 필요하다. 일반 사용자는 조회/실행할 수 없다.

- `GET /api/v1/admin/worships/discovery?page=0&size=20`: 다음 실행, 실행 중 여부, 마지막 오류, 영상별 이력. lease 토큰·OAuth·AI 키를 노출하지 않는다. IMPORTED는 요약 완료가 아니라 예배·작업 등록 완료를 뜻하며 `worshipId`로 기존 작업 조회 API를 사용한다.
- `POST /api/v1/admin/worships/discovery`: 202, 탐색 요청을 DB에 기록. 워커가 다음 tick(최대 약 1분, 실행 중이면 그 이후)에 처리한다. 탐색 자동 예약을 꺼도 수동 실행할 수 있으나 워커는 켜져 있어야 한다.
- `POST /api/v1/admin/worships/discovery/{videoId}/retry`: REVIEW_REQUIRED를 WAITING으로 돌리고 48시간 대기 기간을 다시 시작한 뒤 탐색 요청. IMPORTED/SKIPPED는 재등록하지 않는다.
- 이미 등록된 예배의 AI 재실행: 기존 `POST /api/v1/worships/{id}/summary`. 자동 탐색 재실행으로 완료/실패 요약을 무제한 새로 만들지 않는다.

```sh
curl -u "$SUMMARY_LOCAL_USERNAME:$SUMMARY_LOCAL_PASSWORD" \
  -X POST http://localhost:8080/api/v1/admin/worships/discovery
curl -u "$SUMMARY_LOCAL_USERNAME:$SUMMARY_LOCAL_PASSWORD" \
  http://localhost:8080/api/v1/admin/worships/discovery
```

실제 API 클라이언트의 읽기 전용 탐색 테스트(AI 호출/예배 생성 없음):

```sh
source .env.youtube
YOUTUBE_DISCOVERY_LIVE_TEST=true ./mvnw -Dtest=LiveYoutubeDiscoveryTest test
```

결과는 Git 제외 `.youtube-test/discovery-preview.json`에 저장된다. 평소 테스트에서는 네트워크 테스트가 자동 제외된다.

## 예약·재시도·경합 정책

- 설정이 없으면 워커·탐색·기존 예배 예약은 OFF다. `.env.summary.example`은 워커·채널 탐색·탐색 결과 자동 공개를 ON으로 설정한다. 실제 활성화 전 아래 최초 실행 범위를 확인한다.
- `SUMMARY_SCHEDULE_ENABLED=true`: `SUMMARY_CRON`에 따라 실행. 기본 매주 월요일 06시, Asia/Seoul.
- 대상: 등록된 PUBLISHED 예배, 예배 시각이 지났고 영상 ID가 있으며 **기존 버전·작업이 전혀 없는 예배**. 과거 미처리 예배도 포함하므로 최초 활성화 전 대상 목록을 확인한다.
- 수동 초안이 있거나 처리 실패 이력이 있으면 다음 예약 실행에서 다시 생성하지 않는다. 실패 작업의 자동 재시도는 동일 작업 안에서 처리하며, 소진 후 관리자가 재실행한다.
- 기본 총 4회 시도. 자막 미준비, HTTP 429/5xx, 네트워크/일시 저장 실패는 15/30/45분 후 재시도. 인증/권한/잘못된 구간/모델 거절·잘린 응답/설교 없음은 즉시 FAILED.
- 예배 행 잠금으로 예약과 수동 실행·여러 워커의 경합을 직렬화한다. 워커는 DB 작업을 claim하고 외부 호출은 DB 트랜잭션 밖에서 수행한다.
- 10분 lease와 매 단계 갱신, 실행별 token으로 서버 재시작 후 회수 및 오래된 워커 결과 반영을 차단한다. 프로세스가 결과 저장 직전에 죽으면 외부 호출이 중복될 수 있다. 외부 과금까지 exactly-once를 보장하지 않는다.
- 실패 단계 checkpoint가 있으면 같은 작업 재시도 시 재사용한다. 작업 취소/영상 변경은 진행 중 결과 반영을 차단한다.
- 영상 변경 시 세대를 증가시키고 게시본을 해제한다. 옛 버전은 기록으로 남지만 새 영상에 게시할 수 없다.
- `SUMMARY_AUTO_PUBLISH=true`는 게시본이 없고 작업 시작 이후 관리자 편집·게시·숨김이 없을 때만 적용한다. 이미 게시된 요약은 자동 교체하지 않는다. 수동 편집본/이전 공개본은 재실행 실패에도 유지한다.

## 운영 제한과 확인 항목

- 자막 응답 최대 2MB, AI 입력 JSON 최대 180,000자, 요약 최대 12,000자. 한도를 넘으면 명시적인 오류이며 임의로 앞부분을 잘라 처리하지 않는다. 초장문 자동 분할은 아직 없다.
- 현재 한국어 자막과 본 설교 한 구간을 지원한다. 설교가 없거나 여러 설교가 모호하면 관리자 시간 지정이 필요하다. 전사 품질·설교 경계·요약의 의미 정확도는 관리자 검토 대상이다.
- 성공한 AI 응답의 입력/출력 토큰을 누적한다. 실패 호출·재시작 직전 응답의 과금까지 정확히 집계하지 않으며 비용 USD를 추정해 꾸며 넣지 않는다.
- 서버는 비밀키와 공급자 응답 본문을 로그/공개 오류에 넣지 않는다. OAuth 토큰 원문을 RDB/Mongo에 저장하지 않는다.
- Mongo checkpoint 저장 직후 RDB 반영 전에 실패하면 참조 없는 문서가 남을 수 있다. 원문 삭제 정책/백업/정리 작업은 운영 보관 기간 결정 후 추가한다.
- 앱 UI, 홈 전체 집계 API, 전체 JWT 로그인 및 확장 RBAC 구현은 이번 변경 범위가 아니다. 예배 상세/최신 API에서 앱 연동을 제공한다.

## 검증

```sh
./mvnw spotless:check test
```

테스트는 H2와 가짜 외부 응답으로 원문 범위, 시간 지정, 채널 검사·자막 선택, 잘린 AI 응답 거부, 수동 게시, 공개본 보호, 동시 접수, lease 회수, 취소/세대 변경, 권한 회수, 예약 중복·제한 재시도를 확인한다. YouTube 실계정 탐색은 선택 실행 테스트로 별도 확인한다. Claude 실호출은 아래 카드뉴스 검증 기록으로 확인했다. 실제 MariaDB DDL 적용 및 Mongo 저장은 운영 환경에서 별도 확인해야 한다.

실계정 확인 순서: 채널 OAuth 연결 → 등록된 한국어 자막 영상 1건 접수 → 관리 API에서 원문·선택 구간 확인 → 초안 교정/게시 → 공개 조회 → 재실행 실패·재시도 확인. 자동 게시와 예약 실행은 이 확인 이후 켠다.

공식 계약 근거:
- https://developers.google.com/youtube/v3/docs/playlistItems/list
- https://developers.google.com/youtube/v3/docs/videos
- https://developers.google.com/youtube/v3/docs/captions/list
- https://developers.google.com/youtube/v3/docs/captions/download
- https://developers.google.com/identity/protocols/oauth2/native-app
- https://platform.claude.com/docs/en/api/messages/create

## 다운로드한 OAuth JSON으로 바로 테스트

Desktop 클라이언트 JSON이 있으면 환경변수로 비밀값을 옮기지 않고 연결할 수 있다:

```sh
python3 scripts/connect-youtube.py --client-secrets client_secret_본인파일.json
python3 scripts/test-youtube-captions.py
python3 scripts/test-youtube-captions.py --video 'https://www.youtube.com/watch?v=영상ID'
```

브라우저 최초 동의 후 `.env.youtube`에 클라이언트 ID·시크릿·refresh token을 함께 저장한다. 테스트는 채널/영상/자막을 조회하며 채널 콘텐츠를 변경하지 않는다. 자막 파일은 Git에서 제외된 `.youtube-test/`에 저장한다. 다운로드 결과의 channelId를 서버 `YOUTUBE_CHANNEL_ID`에 설정한다.

## 최초 실계정 검사 결과

영상 `KWuxcmjCuPs`로 OAuth 토큰 발급, 영상 정보 조회, 한국어 자동 자막 목록 조회까지 성공했다. 자막 다운로드는 HTTP 403 forbidden이며, 같은 인증의 `channels.list(mine=true)`는 빈 목록이었다. 현재 토큰은 대상 채널 연결 확인 전이므로 운영용 연결 완료로 간주하지 않는다.

채널 소유 Google 계정 및 OAuth에서 선택한 채널을 확인해야 한다. YouTube Studio에서 초대받은 관리자/편집자 권한은 YouTube API를 지원하지 않는다는 Google 안내가 있으므로 Studio 관리 가능 여부만으로 API 접근을 보장하지 않는다: https://support.google.com/youtube/answer/9481328?hl=ko

Mac Python 인증서 경로 오류는 시스템 CA(`/etc/ssl/cert.pem`)를 신뢰 목록에 추가해 해결했으며 TLS 검증은 유지한다.

### 채널 재선택 후 검증 성공

동일 영상 `KWuxcmjCuPs`에 대해 올바른 채널로 OAuth를 다시 연결하여 검증했다. `channels.list(mine=true)`에서 `서울여대 대학교회 주뜨청년부` (`UC37tSJUSE2CydoePPXa9MUw`)가 확인되었고, 한국어 자동 자막 SRT 다운로드에 성공했다(138,063바이트, 시간 cue 1,919개). 앞선 403은 이 재연결로 해결되었다. 검증한 토큰과 채널 ID는 Git 제외 파일 `.env.youtube`에 반영했다. 이 결과는 자막 수집 검증이며 Claude 호출과 전체 서버 파이프라인 검증을 의미하지 않는다.

## 카드뉴스 콘텐츠 형식 (sermon-v3-cardnews)

YouTube `snippet.title` 원문과 서버에서 파싱한 `sermonTitle`, `verseReference`, `preacherName`을 보존한다. 예를 들어 `내가 여기 있나이다`를 `내가 여기 있습니다`로 바꾸지 않는다. 형식이 다르면 원제목 전체를 유지하고 누락 정보를 추측하지 않는다. 새 앱 요약은 제목 머리말이 없는 3문단 텍스트이며 제목은 별도 메타데이터 필드를 사용한다. 기존 Markdown 게시본은 그대로 읽을 수 있다.

- `content.appParagraphs`: 3문단, 각 60자 이내. 본문/중심 주제, 주요 적용, 핵심 메시지.
- `content.summaryLines`: 3문장, 각 45자 이내. 불렛 표지에 사용하며 줄글 표지는 공백으로 이어 붙인다.
- `content.prayers`: 3~4개, 각 40자 이내의 하소서 청원문과 `sourceIds`. 근거 ID는 목사님의 결단 기도 안에 있어야 한다. `prayerRefrain`은 실제 원문과 일치하는 경우만 표시한다.
- `content.keywords`: 3개, 제목·최대 3문장·인용 후보 ID·하단 키워드·그림 선택. 서버가 본 설교 원문을 짧은 완결 문장 후보로 만들고 AI는 그중 하나를 선택한다. 서버가 후보에 연결된 문장과 원본 자막 ID를 복사하므로 AI가 인용문을 다시 쓰지 않는다. 제목+문장+인용은 200자 이내.
- `content.featuredQuoteIndex`: 핵심 카드 3장 중 대표 인용을 보여 줄 카드의 0 기반 인덱스. 대표 인용은 55자 이내이며 화면에는 하나만 표시한다. 이 필드가 없는 기존 JSON은 마지막 핵심 카드를 사용한다.
- `content.questions`, `closing`: 적용 카드의 질문 3개와 마무리 문장.
- `seriesTitle`/`seriesPart`: 명시된 시리즈명·회차가 있을 때만 사용하도록 지시한다. 개인 실명 간증·헌금액·특정인 언급은 제외하도록 지시하며, 금액·전화번호 패턴은 서버에서도 거부한다. 의미적 누락/왜곡과 개인정보 전체를 서버 검사가 보증하지는 않으므로 운영 검토가 필요하다.

날짜는 전체 자막의 `다음 주일 X월 Y일`에서 7일을 빼고 실제 방송 시작일(일반 업로드는 공개일)과 대조한다. 다음 주 날짜의 일요일 여부·기준일과 2일 이내 일치·연말 연도 변경을 검사한다. 광고가 없으면 영상 기준일을 사용하고 `dateSource`로 출처를 구분한다. 모순은 `WORSHIP_DATE_CONFLICT`로 중단한다. ASR이 날짜를 숫자로 인식하지 못하거나 늦게 업로드한 일반 영상은 운영자 확인이 필요하다.

서버가 인용문을 원문에서 복사한 뒤 길이와 카드 구성을 검사한다. AI 분리에서 기도 범위에 `[노래]`가 포함되면 근거 ID를 전달해 한 번만 재분류한다. 콘텐츠 형식/인용 검증 실패도 한 번만 교정 요청하며 계속 실패하면 게시하지 않는다. 이 교정은 추가 API 비용이 발생하고 성공 결과의 토큰 수에 합산한다. 기도를 확인할 수 없으면 `PRAYER_NOT_FOUND`, 잘못된 기도 범위는 `INVALID_PRAYER_RANGE`, 불일치 인용은 `AI_UNSUPPORTED_QUOTE`이다.

### HTML 저장과 앱 연동

고정 템플릿은 `src/main/resources/cardnews/style.css`, `navigation.js`와 `CardnewsRenderer`에 있다. 첨부 주보 스타일(흰 배경·코랄·손글씨·선 SVG), 스크롤 스냅·하단 점·방향키를 적용한다. 기도 카드는 구분선 불렛, 핵심 카드는 `01` 형식 번호, 적용 카드는 `Q1` 형식 질문으로 역할을 구분한다. 대표 인용과 적용 결론은 왼쪽 코랄 선으로 강조한다. 그림은 준비된 밀/양/나귀/장작/씨앗/등잔 중 설교에 맞게 선택한다. 2~6번 카드 하단은 페이지 번호만 표시해 상단 주제와 중복되는 설명을 두지 않는다. 기본 360×480이며 작은 모바일 화면은 폭에 맞춘다. Google Fonts를 사용하므로 폰트 로딩에는 네트워크가 필요하다.

**이번 구현은 HTML 제공이며 PNG 이미지 생성/업로드는 포함하지 않는다.** 로컬 경로를 앱에 전달하지 않는다. 서버에서는 HTML 3종과 추출 SRT를 MongoDB `worship_summary_cardnews`의 불변 문서에 저장하고, `SummaryVersion`에 `weekly_content`(LONGTEXT JSON), `cardnews_doc_id`(VARCHAR 50), `worship_date`(DATE), `date_source`(VARCHAR 40)를 저장한다. JPA Entity/Repository와 Mongo Document/Repository 모두 연결했다. local/dev의 `ddl-auto=update`는 새 필드를 추가하며 prod의 `validate`에는 4번 마이그레이션이 필요하다. 기존 텍스트 게시본의 추가 필드는 null이다.

| 메서드 | 경로 | 용도 |
| --- | --- | --- |
| GET | `/api/v1/worships/{id}/summary/cardnews` | 게시된 6장 HTML |
| GET | 위 경로 + `?variant=bullet` 또는 `?variant=prose` | 게시된 표지 1장 |
| GET | `/api/v1/admin/worships/{id}/summary/versions/{versionId}/cardnews` | 관리자 초안/버전 HTML, 같은 variant 지원 |
| GET | `/api/v1/admin/worships/{id}/summary/versions/{versionId}/sermon.srt` | 관리자 추출 자막 다운로드 |

공개 요약 JSON의 `cardnewsUrl`, `bulletCardUrl`, `proseCardUrl`과 `content`, `worshipDate`, `dateSource`를 사용한다. 앱은 URL에 서버 base URL을 붙여 WebView로 열거나 구조화된 content를 자체 UI로 표시할 수 있다. 앱 화면 코드는 이 저장소에 없어 별도 연결해야 한다. 구형/수동 텍스트 버전은 카드 URL이 없으므로 텍스트 화면으로 처리한다. 미게시/숨김/삭제 예배의 HTML은 공개되지 않는다. 외부 HTML을 그대로 저장하지 않고 모든 콘텐츠를 이스케이프하며, 응답에 CSP·nosniff·no-store를 적용한다.

제목 수정 후에는 `refreshTranscript=true`로 재실행한다. 기존 scope가 없는 checkpoint는 새 형식으로 다시 분리하며 기존 게시본은 자동 교체하지 않는다. 재실행·렌더링·Mongo 저장 실패 시 기존 게시 포인터를 유지한다. Mongo 저장과 JPA 참조 저장은 분산 트랜잭션이 아니므로 그 사이 실패한 참조 없는 문서는 남을 수 있다. 원문과 동일한 운영 보관/정리 정책이 필요하다.

### 자동 탐색 실계정 확인 (2026-09-05)

실제 서버용 `YoutubeUploads` 클라이언트로 OAuth → 채널 업로드 목록 3페이지 → 영상 상세 선별을 읽기 전용으로 실행했다. 최근 예배 후보 2건이 확인되었다. `5fY27QOilNI`는 완료된 라이브 아카이브이고, 같은 제목의 `Znz1lUjevlo`는 완료 조건을 충족하지 않아 대기 대상으로 판별했다. 결과는 `.youtube-test/discovery-preview.json`에 저장했다. AI·DB 쓰기를 수행하지 않은 검증이다.

자동화 테스트는 37건 통과했고, 별도 실계정 조회 테스트 1건도 통과했다. 자동 생성 DRAFT가 요약 완료 후에만 공개되는지, 중복·삭제 보호, 48시간 대기 만료, lease 회수, 설정 실패 시 생성 롤백, 편집 후 자동 공개 차단, 관리자 비동기 요청을 확인했다. MariaDB 마이그레이션은 실행하지 않았다(로컬 Docker daemon 미실행). 이 최초 탐색 검증 시점에는 Claude 키·모델이 없어 요약 생성은 수행하지 않았다. 이후 카드뉴스 실호출 결과는 아래에 기록한다. 월요일 운영 실행은 아직 검증 전이다.

JPA 보완 검증: 빈 DB 스키마 생성 후 FK·영상 고유 제약·UUID 길이, 초기 행 동시 생성 및 기존 상태 보존을 통합 테스트한다. MariaDB용 DDL 생성 테스트도 키 collation과 FK를 검사한다. 실제 MariaDB 서버 적용 검증과는 구분한다.


### Claude 키 설정과 파일 요약 테스트

`api/.env.summary`에 `export ANTHROPIC_API_KEY='발급받은 키'`를 입력하고 저장한다. 이 파일은 Git에서 제외한다. `.env.summary.example`에는 실제 키를 넣지 않는다. 최초 테스트에서는 자동 탐색을 끄고 영상 1개만 실행한다.

```sh
python3 scripts/test-claude-summary.py --video TPZAmCs3eFg
```

도구는 `.env.summary`와 `.env.youtube`에서 필요한 값만 읽고 파일 내용을 쉘 코드로 실행하지 않는다. 실제 서버의 `YoutubeCaptions`와 `ClaudeSummaryAi`로 자막 다운로드 → 문장 ID 구간 판별 → 원문 구간 추출 → 설교 요약을 실행한다. **Claude API 사용료가 발생한다.** DB나 Docker 없이 실행할 수 있으며 앱 DB 저장·공개는 하지 않는다.

`SUMMARY_MODEL`을 지정하면 그대로 사용한다. 비워두면 Models API 응답에서 첫 Sonnet 모델을 선택하며 실행 로그와 결과 보고서에 모델 ID를 기록한다. 운영 서버에는 테스트로 확인한 모델 ID를 `SUMMARY_MODEL`로 명시한다.

`.youtube-test/{영상ID}-cardnews-{실행시각}/`에 `sermon_{book}{chapter}_{YYYYMMDD}.srt`, `cardnews_{book}{chapter}.html`, `card_{book}{chapter}_bullet.html`, `card_{book}{chapter}_prose.html`, `app-summary.txt`, `content.json`, `report.json`이 저장된다. 이 명시적 로컬 테스트만 디버깅용 AI 응답을 Git 제외 폴더에 기록하며 요청 헤더·키는 기록하지 않는다. 일반 Maven 테스트에서는 실제 Claude 호출 테스트가 제외된다. 이 파일 테스트 성공과 앱 DB 저장·공개 성공은 별도로 검증한다.


### 카드뉴스 실호출 및 회귀 검증 (2026-09-05)

`TPZAmCs3eFg`에 대해 실제 YouTube OAuth 다운로드와 `claude-sonnet-5` 호출로 생성했다. 최종 성공 실행은 분리 2회(기도 범위 내 찬양 검출 후 한 번 교정), 콘텐츠 1회이며 입력 210,612 / 출력 1,912토큰이다. 이는 최종 실행의 사용량이며 앞선 프롬프트 조정 테스트 비용은 포함하지 않는다.

- 원제목: `긍휼과 가능성`, 본문 `마 9:35-38`, 김요한 목사님.
- 광고 `다음 주일 8월 30일`로 예배일 2026-08-23 확인.
- 전체 추출 496~1623번(28:21.399~1:19:50.560), 봉독 뒤 찬양 514~539번 제외.
- 본 설교 540~1384번, 목사님 결단 기도 1565~1623번. 전체 추출에서는 기도 전 응답 찬양을 유지한다.
- 결과 폴더: `.youtube-test/TPZAmCs3eFg-cardnews-1788602880406/`. HTML 6장·불렛/줄글 표지·SRT·앱 요약·구조화 콘텐츠·검증 보고서를 저장했다.
- 완결된 원문 인용 후보에서 선택하며, 생성된 인용문을 원문처럼 표시하지 않는다. 직접 인용은 ASR 원문 표기라 일부 띄어쓰기/인식 오류가 남을 수 있다.
- 별도 로컬 Chromium에서 HTML 3종 × 320/390/420px 총 9가지 크기를 검사했다. 카드 넘김·점 인디케이터·480px 높이·글자와 그림 겹침 방지를 확인했다. 긴 내용은 템플릿 스크립트가 글꼴 크기를 조정한다.
- Maven 자동 테스트 46건 통과, 외부 API 실호출 테스트 2건은 일반 실행에서 제외한다. JPA 버전 저장·미게시 HTML 404·게시 HTML 200·표지 변형·저장 실패 시 기존 게시본 보존·숨김 후 404를 포함한다. Mongo 저장은 mock이며 실제 MariaDB/Mongo 적용을 의미하지 않는다.

로컬 `.env.summary`에는 확인된 모델 ID를 설정했다. 로컬 테스트용 자동 탐색 비활성 설정은 유지했다. 운영 예약은 기존 월요일 06시(Asia/Seoul)이며, 실제 DB 적용/서버 실행/앱 WebView 연결은 별도이다.
