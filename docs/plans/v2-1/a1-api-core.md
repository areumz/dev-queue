# v2-1a-1 API 핵심 + url_key 구현 계획

> 설계 문서: [docs/brainstorming/v2-1/a1-api-core-brainstorming.md](../../brainstorming/v2-1/a1-api-core-brainstorming.md)

**목표:** 글·단어·팝업을 `/api` JSON으로 열고, URL 정규화(`url_key`)로 같은 글의 중복 저장을 막는다. Thymeleaf 화면은 그대로 동작한다.

**방식:** `/api` 컨트롤러는 기존 Service를 부르는 얇은 층이다. `UrlNormalizer`(순수 Java)가 키를 만들고, Flyway 3단계(V6 칸 추가 → V7 Java 백필 → V8 NOT NULL·유니크)로 DB를 바꾼다. PR은 1개, Task 7개다.

**기술:** Java 25, Spring Boot 4.1.1, Spring Security(세션), Spring Data JPA, Flyway, Testcontainers MySQL 8.0

## 공통 제약

- 브랜치: `feature/v2-1a1-api-core`(main에서 분기). 지금 main에 있는 문서 파일(`docs/brainstorming/v2-1/`, `docs/decisions/0006`, 이 계획)은 브랜치를 만들 때 함께 가져간다.
- TDD: 실패하는 테스트를 실행해 실패를 확인한 뒤 구현한다.
- 커밋은 승인 후 Task별로 한다. **실패하는 테스트 상태로는 커밋하지 않는다.** 메시지는 `feat:`, `fix:`, `docs:` 형식의 영어 소문자 요약이다.
- 만든 `V*.sql`은 고치지 않는다. `ddl-auto=validate`.
- 비즈니스 로직은 Service에 둔다. Repository를 바꾸면 `repository/` 인터페이스, `jpa/` 어댑터, Spring Data 인터페이스, `memory/` 구현을 모두 맞춘다.
- 컨트롤러·통합 테스트는 클래스에 `@IntegrationTest @Transactional`, 로그인은 `TestAuth.loginAs(user)`, 쓰기 요청에는 `.with(csrf())`. 남의 리소스는 404를 기대한다. **동시 요청 테스트는 `@Transactional`을 붙이지 않는다**(실제로 커밋하고 `@AfterEach`에서 지운다).
- git worktree를 쓰지 않는다.
- 검증은 Docker가 켜져 있어야 한다. 각 Task 끝에 `./gradlew checkstyleMain spotbugsMain test`. CI job 이름 `code-quality`는 바꾸지 않는다.

## 주의해서 볼 곳

1. **`url_key` 열은 대소문자를 구분해야 한다**(`utf8mb4_bin`). 기본 정렬을 쓰면 `/A`와 `/a`가 같은 글로 막힌다. Task 2.
2. **기존 테스트가 `Article`을 직접 만든다**(약 20곳). 그래서 `Article` 생성자가 `url`에서 키를 직접 계산하게 해서 기존 테스트를 안 건드린다. 단, 메모리 저장소 테스트가 `"url"` 같은 잘못된 주소를 쓴다. 그 테스트의 주소만 고친다. Task 2.
3. **Java 마이그레이션 클래스 이름 `V7__…`은 Checkstyle `TypeName`에 걸린다.** 이 파일만 예외로 둔다. Task 2.
4. **동시 저장 충돌은 `saveAndFlush` 시점에 터진다.** 수정은 `save`만으로는 커밋 시점까지 안 터지므로 `saveAndFlush`를 쓴다. Task 3.
5. **CSRF 저장소를 바꾸지 않는다.** Google 로그인 코드가 `HttpSessionCsrfTokenRepository`로 토큰을 갈아끼운다. `GET /api/csrf`만 추가한다. Task 4.
6. **`/api`가 아닌 경로의 동작이 바뀌면 안 된다.** 각 Task 끝의 전체 테스트가 안전망이다.

## 설계와 달라지거나 구체화한 곳

| 설계 | 계획 | 이유 |
| --- | --- | --- |
| CSRF를 쿠키로 | `GET /api/csrf` (설계·ADR을 이미 고침) | 주의 5번 |
| Service가 `url_key`를 계산 | `Article` 생성자·`changeUrl`이 계산하고 Service는 같은 `UrlNormalizer`로 미리 중복 검사 | 주의 2번 |
| 목록·상세 응답에 저장 시각 | 넣지 않음 | `article`에 `created_at`이 없다. b에서 추가 |
| 동시 저장 충돌 | 제약 이름(`uk_article_user_url_key`)이 맞을 때만 중복으로 바꾼다. `articleId`는 `null` | 다른 무결성 오류를 가리지 않는다 |
| 팝업 응답의 글 제목·도메인 | `ArticleRepository.findAllById`를 추가해 한 번에 조회 | 최대 3단어라 쿼리 수가 늘지 않는다 |
| 단어 외움 토글 응답 | `204` | 설계 2장 "응답 코드" |
| 글 읽음 토글 API | 만들지 않음(설계도 고침) | 새 디자인이 3단계 상태라 곧 버려진다. a-3에서 상태 API |
| 기존 테스트는 안 건드림 | `UserEventRecordingTest`의 주소를 바꿈 | 같은 URL을 두 번 저장하던 테스트라 이제는 의도대로 거절된다 |
| 경로·쿼리는 디코딩하지 않음 | `url_key`에서 UTF-8로 올바른 비ASCII `%` 인코딩(한글 등)은 푼다. ASCII·잘못된 인코딩은 그대로(16진수 대문자) | 인코딩된 채 두면 한글 주소의 키가 512자를 넘었다 |

## 바뀌는 파일

| 파일 | 작업 | 역할 | Task |
| --- | --- | --- | --- |
| `url/UrlNormalizer.java`, 테스트 | 생성 | 정규화 규칙, 표시용 호스트 | 1 |
| `db/migration/V6…sql`, `V7__BackfillArticleUrlKey.java`, `V8…sql` | 생성 | 칸 추가, 백필, NOT NULL·유니크 | 2 |
| `config/checkstyle/checkstyle.xml` | 수정 | `V*.java` 클래스 이름 예외 | 2 |
| `domain/Article.java` | 수정 | `urlKey` 필드, 생성자·`changeUrl`이 계산 | 2 |
| `support/MigrationBackfillTest.java` | 생성 | 임시 스키마로 V6~V8 백필 검증 | 2 |
| `repository/memory/MemoryArticleRepositoryTest.java` | 수정 | 잘못된 주소 고침 | 2 |
| `repository/ArticleRepository.java` 외 3개 | 수정 | `findByUserIdAndUrlKey`, `saveAndFlush`, `findAllById` | 3, 6 |
| `exception/DuplicateArticleException.java` | 생성 | 중복 저장 | 3 |
| `service/ArticleService.java` | 수정 | 중복 검사, `findMyByUrl` | 3 |
| `controller/ArticleController.java` | 수정 | 중복 안내(화면) | 3 |
| `service/ArticleDuplicateTest.java`, `ArticleDuplicateConcurrencyTest.java` | 생성 | 중복 규칙, 동시 저장 | 3 |
| `controller/api/ApiError.java`, `ApiExceptionHandler.java`, `ApiSecurityHandlers.java` | 생성 | 에러 JSON, 401·403 JSON | 4 |
| `controller/api/CsrfApiController.java`, `MeApiController.java` | 생성 | 토큰, 내 정보 | 4 |
| `config/SecurityConfig.java` | 수정 | `/api` 인증·거부 처리 | 4 |
| `controller/api/ArticleApiController.java`, `ArticleDto.java`, `ArticleRequest.java` 외 | 생성 | 글 API, `lookup` | 5 |
| `controller/api/VocabularyApiController.java`, `PopupApiController.java`, DTO | 생성 | 단어·팝업 API | 6 |
| `service/VocabularyService.java` | 수정 | `todayPopup` | 6 |
| `docs/…`, `CLAUDE.md` | 수정 | 상태, 규칙, 배포 순서 | 7 |

## Task 순서

1. **`UrlNormalizer`:** 규칙 표 테스트 → 구현. DB 없이 단위 테스트.
2. **마이그레이션과 엔티티:** V6~V8, 백필 테스트(임시 스키마), `Article.urlKey`.
3. **중복 거절:** 저장소·예외·Service·화면 안내, 동시 저장 테스트.
4. **`/api` 토대:** 401·403·에러 JSON, `GET /api/csrf`, `GET /api/me`.
5. **글 API + `lookup`.**
6. **단어·팝업 API.**
7. **문서·운영 순서 정리.**

## 운영 배포 순서(Task 7에서 문서에 남김)

1. 운영 DB 백업
2. 로컬에서 운영 DB 복사본으로 먼저 시작해 본다.
3. 문제없으면 새 jar 배포 → 시작할 때 Flyway가 V6~V8을 적용(백필 포함). 정규화에 실패하는 글이 있으면 시작이 멈춘다.
4. 되돌릴 때: 새 칸은 옛 앱이 모르는 칸이라 옛 앱에서는 글을 저장할 수 없다(NOT NULL). 옛 앱으로 되돌리려면 `V8`의 NOT NULL을 먼저 풀어야 한다. 되돌렸다가 나중에 다시 새 앱을 올릴 때는, 빈(NULL) 키를 채우고 NOT NULL을 되살리는 새 마이그레이션을 추가한다.
