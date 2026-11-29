# API Route Scaffold

이 문서는 `DB_API_최종본.xlsx`를 기준으로 이 레포에 먼저 잡아둔 API 골격을 정리한다. 예배 CRUD와 설교 요약 파이프라인은 구현되었으며, 다른 도메인은 담당 구현 전까지 스텁이다. 설교 요약의 최신 계약·운영 방법은 [설교 요약 가이드](worship-summary.md)를 따른다.

## 구현 기준

- Controller는 요청 매핑과 DTO 바인딩만 담당한다.
- 미구현 도메인의 Service는 `NOT_IMPLEMENTED`를 던진다. 예배/요약 서비스는 실제 로직을 실행한다.
- DB 접근은 도메인별 `entity`와 `repository` 패키지에서 JPA 기준으로 구현한다.
- MongoDB 컬렉션은 `document`와 MongoRepository로 분리한다.
- 응답은 `ApiResponse<T>`로 통일한다.
- 앱 API는 `/api/v1/{복수 리소스}` 규칙을 따른다.
- Spring Security OAuth2 시작 경로인 `/oauth2/authorization/kakao`는 `/api/v1` 예외로 둔다.

## 도메인별 진입점

| 도메인 | Controller | Service | Entity/Repository |
| --- | --- | --- | --- |
| Auth | `domain/auth/controller/AuthController.java` | `domain/auth/service/AuthService.java` | `domain/auth/entity`, `domain/auth/repository` |
| Member | `domain/member/controller/MemberController.java` | `domain/member/service/MemberService.java` | `domain/member/entity`, `domain/member/repository` |
| Worship | `domain/worship/controller/WorshipController.java` | `domain/worship/service/WorshipService.java` | `domain/worship/entity`, `domain/worship/repository` |
| Worship Summary | `domain/worship/controller/WorshipSummaryController.java` | `domain/worship/service/WorshipSummaryService.java` | `domain/worship/entity`, `domain/worship/repository` |
| Platform | `domain/platform/controller/PlatformController.java` | `domain/platform/service/PlatformService.java` | `domain/platform/entity`, `domain/platform/repository` |
| Home | `domain/home/controller/HomeController.java` | `domain/home/service/HomeService.java` | `domain/home/entity`, `domain/home/repository` |

## 현재 상태

- 공개 조회 API는 보안 설정에서 `permitAll`로 열어두었다.
- 쓰기/관리성 API는 인증 필요 상태로 둔다.
- JWT 필터는 아직 구현 전이다. 예배 관리 API는 DB의 현재 ACTIVE/ADMIN을 검사하며, 별도 `summary-local` 프로필에서만 단독 확인용 Basic 인증을 지원한다. 로그인 브랜치 통합 시 회원 ID 인증 계약을 연결해야 한다.
- 예배/요약 외에 남아 있는 스텁 API는 `501 NOT_IMPLEMENTED`를 반환한다.
- Flyway migration은 사용하지 않는다. 설교 요약 추가 스키마·기존 데이터 이관은 `docs/migrations/worship-summary-pipeline.sql`을 적용한다.

- 관리자 채널 탐색 상태/비동기 실행: `GET/POST /api/v1/admin/worships/discovery`
- 검토 필요 영상 재확인: `POST /api/v1/admin/worships/discovery/{videoId}/retry`
