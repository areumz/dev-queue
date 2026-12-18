# v2-1a-1 API 핵심 + url_key 설계

> 상위 문서: [v2-1 개요](README.md)<br />
> 앞 단계: [v2-0 d-2](../v2-0/d2-token-popup-login-limit-brainstorming.md)<br />
> 구조 결정: [ADR 0006](../../decisions/0006-session-cookie-same-origin.md)<br />
> 목표: 글·단어·팝업을 **JSON API**로 열고, **URL 정규화(`url_key`)로 같은 글의 중복 저장을 막는다.** Thymeleaf 화면은 그대로 동작한다.

---

## 0. 이번 단계의 목적

- Next.js(b)와 확장 프로그램(c)이 쓸 API의 **뼈대와 규칙**(401, 에러 JSON, CSRF, 소유권 404)을 먼저 고정한다.
- "같은 글"을 판단하는 기준(`url_key`)을 만든다. 중복 저장 방지, 확장 프로그램의 "이미 저장한 글인가" 확인(`lookup`), 이후 추천이 모두 이 값을 쓴다.
- 비즈니스 로직은 기존 Service를 그대로 쓴다. 새 컨트롤러는 요청을 받아 Service를 부르고 JSON으로 돌려주는 얇은 층이다.

---

## 1. 범위

**넣는 것**

- `/api/**` 컨트롤러: 글(목록·상세·생성·수정·삭제·메모), 단어(추가·외움 토글·삭제), 오늘의 팝업(조회·확인), 내 정보(`/api/me`), `lookup`
- `/api` 전용 규칙: 로그인 안 됨 → 401 JSON, 에러 → `{code, message}` JSON, CSRF 토큰 조회 `GET /api/csrf`
- `UrlNormalizer`, `article.url_key` 컬럼(기존 글 백필 + NOT NULL + `(user_id, url_key)` 유니크), 중복 저장 거절(409)
- 기존 Thymeleaf 글 저장·수정 화면에서 중복 안내

**넣지 않는 것**

- 로그인·가입·인증·재설정·Google 연결·마이페이지·탈퇴 API → a-2
- Next.js 화면 → b. "진행 중" 상태, 영상/문서 구분, 홈 통계, 직군 → b 또는 이후
- 확장 프로그램용 CORS → c
- OpenAPI 문서 자동 생성(springdoc). 프론트 타입은 b에서 손으로 쓴다. 불편해지면 그때 도입
- Thymeleaf 삭제 → b
- 다른 사용자 데이터를 쓰는 기능(추천), 본문 수집

---

## 2. 결정 사항

| 항목 | 결정 | 이유 |
| --- | --- | --- |
| 화면과의 관계 | Thymeleaf 컨트롤러는 그대로 두고 `controller/api/` 패키지에 새 컨트롤러를 추가 | b가 끝날 때까지 배포 사이트가 계속 동작한다. |
| 로직 위치 | 기존 Service 재사용. 새 로직(중복 검사, url_key 계산)도 Service에 둔다 | CLAUDE.md 규칙. 두 화면이 같은 규칙을 쓴다. |
| 응답 모양 | 엔티티를 그대로 반환하지 않고 **응답용 record(DTO)** 를 만든다. 요청 본문도 record + `@Valid` | 엔티티를 내보내면 내부 필드(`userId` 등)가 새고 DB 구조가 API에 묶인다. |
| 인증 실패 | `/api/**`는 로그인 페이지로 보내지 않고 **401 JSON** | SPA는 리디렉션 HTML을 받아도 쓸 수 없다. |
| CSRF | **세션 방식은 그대로** 두고, `GET /api/csrf`가 현재 토큰(`{headerName, token}`)을 돌려준다. 프론트가 그 값을 `X-CSRF-TOKEN` 헤더로 보낸다. 이 엔드포인트는 로그인 전에도 열려 있다(a-2의 로그인 POST에 필요) | 계획 단계에서 바뀜. 처음 설계는 쿠키 방식이었지만, `OAuthLinkController`와 `GoogleLoginFailureHandler`가 세션 고정 공격을 막으려고 `HttpSessionCsrfTokenRepository`로 토큰을 갈아끼운다. 저장소를 쿠키로 바꾸면 이 코드가 어긋난다. 엔드포인트 방식은 기존 코드를 안 건드린다. |
| CSRF 실패 | `/api`는 403 JSON | 기존 `CsrfErrorPageTest`는 화면용으로 유지 |
| 에러 JSON | `{"code": "...", "message": "..."}`. 코드: `NOT_FOUND`, `INVALID_URL`, `DUPLICATE_ARTICLE`, `INVALID_REQUEST`, `UNAUTHENTICATED`, `FORBIDDEN` | 프론트가 문구가 아니라 코드로 분기한다. |
| 에러 처리 위치 | `@RestControllerAdvice`를 `controller/api` 패키지에만 적용하고 우선순위를 높인다 | 기존 `GlobalExceptionHandler`는 에러 화면(HTML)을 돌려준다. 섞이면 API가 HTML 에러를 준다. |
| 소유권 | 남의 리소스는 404 (ADR 0004) | 변경 없음 |
| 읽음 처리 API | **이번에 만들지 않는다.** 응답의 `read`(true/false)만 보여 준다 | 새 디자인은 읽기 상태가 대기/진행 중/완료 3단계라 토글 API는 곧 버려진다. 상태 API는 a-3에서 만든다. Thymeleaf 화면은 기존 토글을 계속 쓴다. |
| 팝업 API | 조회(`GET`)는 날짜를 소진하지 않는다. 확인(`POST`)이 소진한다 | d-2 규칙 유지 |
| 중복 판단 | **사용자별** `url_key` 기준. 같은 사용자가 같은 키로 저장하면 거절 | 다른 사람은 같은 글을 저장할 수 있다. |
| 중복 응답 | `409 DUPLICATE_ARTICLE` + 기존 글의 `articleId` | 디자인의 "이미 내 큐에 있는 링크예요 → 저장한 콘텐츠 보기" |
| 수정 시 중복 | URL을 바꿔 다른 글과 같아지면 마찬가지로 거절. 자기 자신과 같은 것은 통과 | |
| 동시 저장 | 앱 검사로 먼저 막고, 동시 요청이 통과해도 **DB 유니크 제약**이 거절한다. 위반은 중복 응답으로 바꾼다. 이때는 기존 글 id를 찾지 못하므로 `articleId`가 `null`일 수 있다(프론트는 `lookup`으로 다시 찾는다) | c-3에서 쓴 방식(`DuplicateViolationTest`). 실패한 트랜잭션 안에서 다시 조회하지 않으려는 선택 |
| 응답 코드 | 값을 돌려줄 필요 없는 변경(수정·삭제·메모·토글·팝업 확인)은 `204`, 생성은 `201` + 만든 리소스 | 프론트가 필요하면 다시 조회한다. |
| `url_key` 정렬 규칙 | 열의 문자 집합을 `utf8mb4_bin`으로 둔다 | 기본 정렬은 대소문자를 구분하지 않아서 `/A`와 `/a`처럼 다른 글이 중복으로 잡힌다. 경로는 대소문자를 구분한다. |
| `lookup` | `GET /api/articles/lookup?url=` → `{found: bool, articleId}`. 이벤트는 기록하지 않는다 | 읽기만 한다. 조회 기록은 "열람" 의미를 흐린다. |
| url_key 보관 | 원래 `url`은 그대로 두고 `url_key`를 따로 저장 | 브리프 2-4장 |

---

## 3. URL 정규화 (`url_key`)

순수 Java 클래스 `UrlNormalizer`(DB·Spring 의존 없음)로 만든다. 입력은 이미 http/https로 검증된 URL이다.

**순서**

1. 스킴(http/https)은 키에서 뺀다. 호스트는 소문자, 앞의 `www.` 제거, 기본 포트(80/443) 제거
2. `#` 뒤(fragment) 제거
3. 경로 끝의 `/` 제거(루트 `/`는 빈 경로)
4. **추적 파라미터만 제거**: `utm_*`, `fbclid`, `gclid`, `ref`, `si`(유튜브 공유 링크). 목록은 상수 한 곳에 둔다
5. 남은 파라미터를 이름순으로 정렬(같은 이름은 값 순서 유지). 의미 있는 파라미터(`v`, `id`, `t` 등)는 남긴다
6. 단축 URL: `youtu.be/ID` → `youtube.com/watch?v=ID` (그 뒤 파라미터는 그대로 합침)

**키 형태**: `호스트` + `경로` + (`?` + 정렬된 쿼리). 예: `https://www.youtube.com/watch?v=abc&utm_source=x` → `youtube.com/watch?v=abc`

**예외**

- 파싱할 수 없으면 `InvalidUrlException` (기존 검증과 같은 경로)
- 키 길이 한도는 컬럼 길이(512)다. 넘으면 `InvalidUrlException`. 기존 `url` 컬럼이 255자라 정상 입력은 넘지 않는다.

**테스트 표(규칙마다 한 줄)**: 호스트 대소문자·`www.`, http/https 같음, 끝 `/`, fragment, 추적 파라미터 제거, 의미 있는 파라미터 유지, 정렬, `youtu.be`, 포트, 쿼리 없는 경우, 한글·퍼센트 인코딩 경로(한글은 유니코드로 둔다. UTF-8로 올바른 비ASCII `%` 인코딩(한글 등)만 푼다. ASCII 인코딩(`%2F`, `%26`)과 잘못된 인코딩은 인코딩된 채 두고 16진수만 대문자로)

**추가**: `si`를 추적 파라미터에 넣었다. 브리프에는 없지만 유튜브 공유 링크마다 붙어서 같은 영상을 서로 다르게 취급할 수 있다. `m.youtube.com` 같은 서브도메인 통일은 하지 않는다(필요해지면 추가).

---

## 4. 데이터

Flyway 마이그레이션 3단계. 만든 `V*.sql`은 고치지 않는다.

1. `V6__article_url_key.sql`: `url_key VARCHAR(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL` 추가(대소문자 구분)
2. `V7`: **Java 마이그레이션**으로 기존 글의 `url_key`를 `UrlNormalizer`로 채운다. SQL로는 정규화 규칙을 쓸 수 없어서 Java로 한다(Flyway가 지원). 정규화에 실패하는 행이 있으면 **마이그레이션이 멈춘다**(조용히 건너뛰지 않는다)
3. `V8__article_url_key_unique.sql`: `NOT NULL` + `UNIQUE (user_id, url_key)`

- 운영 DB는 중복 글이 없다고 확인했다. 그래도 배포 전에 백업한다.
- 백필은 그 시점의 정규화 규칙으로 계산한다. 나중에 규칙을 바꾸면 기존 키는 옛 규칙 그대로이므로, 그때 다시 채우는 마이그레이션을 새로 추가한다.
- `url_key`는 Article 엔티티에 필드로 추가한다. 생성·수정 때 Service가 계산한다.

---

## 5. API 목록

모두 `/api` 아래, 로그인 필요, JSON. POST·PUT·PATCH·DELETE는 CSRF 헤더 필요.

| 메서드·경로 | 설명 |
| --- | --- |
| `GET /api/csrf` | CSRF 토큰(`{headerName, token}`). 로그인 전에도 호출 가능 |
| `GET /api/me` | 로그인 사용자 표시 정보(id, 닉네임 등 `LoginUser`가 가진 값) |
| `GET /api/articles?category=` | 내 글 목록 (카테고리 선택) |
| `GET /api/articles/lookup?url=` | 저장한 글인지 확인 |
| `GET /api/articles/{id}` | 글 상세 + 열람 기록(`ARTICLE_VIEWED`) |
| `POST /api/articles` | 저장. 중복이면 409 |
| `PUT /api/articles/{id}` | 제목·URL·카테고리 수정 |
| `DELETE /api/articles/{id}` | 삭제(단어도 함께) |
| `PUT /api/articles/{id}/memo` | 메모 |
| `GET /api/articles/{id}/vocabularies` | 글의 단어 |
| `POST /api/articles/{id}/vocabularies` | 단어 추가 |
| `POST /api/vocabularies/{id}/toggle` | 외움 토글 |
| `DELETE /api/vocabularies/{id}` | 단어 삭제 |
| `GET /api/popup` | 오늘의 단어(최대 3). 소진하지 않음. 글 제목·도메인 포함 |
| `POST /api/popup/confirm` | 체크한 단어 외움 처리 + 오늘 소진 |

**응답에 넣을 것**

- 글: id, title, url, category(코드와 한글 이름), memo, read, 저장 시각이 있으면 포함
- 단어: id, word, meaning, memorized, articleId
- 팝업 단어: 단어 필드 + 글 제목 + 글 도메인 (디자인의 "toss.tech에서 저장"). 단어마다 글을 따로 조회하지 않는다(N+1 방지)

**빌더가 정할 것**: 정확한 JSON 필드 이름과 날짜 형식. 저장 시각이 지금 엔티티에 없으면(`Article`에 `created_at`이 없다) 이번에 넣지 않는다. 목록 정렬 기준은 현재 동작과 같게 둔다.

---

## 6. 보안

- 모든 엔드포인트가 Service의 소유권 검사를 거친다. 컨트롤러에서 다시 검사하지 않는다.
- URL은 http/https만 허용(기존 `requireHttpUrl`). `lookup`의 `url` 파라미터도 같은 검증을 거치고, 잘못된 URL은 400
- 응답 DTO에 `userId`, 비밀번호 관련 값을 넣지 않는다.
- `/api`는 같은 주소에서만 쓰므로 CORS를 열지 않는다.
- `lookup`은 로그인한 본인의 글만 찾는다. 남의 글이 같은 키여도 `found: false`

---

## 7. Task 순서(계획의 뼈대)

1. `UrlNormalizer` + 단위 테스트
2. 마이그레이션 V6~V8(백필 포함) + `FlywayMigrationTest` 확장
3. Service: 생성·수정에 `url_key`, 중복 거절(`DuplicateArticleException`), 동시성 테스트
4. Thymeleaf 저장·수정 화면의 중복 안내
5. `/api` 공통: 401 JSON, 에러 JSON, `GET /api/csrf`(세션 토큰 조회) (기존 폼 CSRF 테스트 통과 확인)
6. 글 API + `lookup`
7. 단어·팝업 API
8. `/api/me`
9. 문서 갱신(README 상태, CLAUDE.md의 정규화 규칙)

---

## 8. 테스트

- **UrlNormalizer**: 3장의 표
- **Service**: 같은 키 두 번 저장 → 거절, 다른 사용자는 허용, 수정으로 중복 → 거절, 자기 자신 수정 → 통과
- **동시성**: `@Transactional` 없이 같은 URL 동시 저장 20개 → 1개만 성공, 나머지 409. 끝나면 데이터 삭제
- **마이그레이션**: 기존 글이 있는 상태에서 V6~V8 적용 → 키가 채워지고 제약이 걸린다
- **API 계약**: 엔드포인트마다 성공 응답, 비로그인 401, CSRF 없는 쓰기 403, 남의 리소스 404, 잘못된 입력 400
- **회귀**: 기존 Thymeleaf 테스트(`FormCsrfFieldTest`, `CsrfErrorPageTest`, 팝업, 소유권)가 모두 그대로 통과
- **쿼리 수**: 글 목록과 팝업 API가 건수에 따라 쿼리가 늘지 않는다(`ArticleListQueryCountTest` 방식)

---

## 9. 위험

- **CSRF**: 세션 토큰 방식은 그대로 두고 `GET /api/csrf`만 추가한다. 전역 설정을 잘못 건드리면 기존 폼이 깨질 수 있다. 기존 CSRF 테스트가 안전망이다.
- **백필 실패**: 정규화할 수 없는 옛 데이터가 있으면 앱이 시작되지 않는다. 배포 전 백업, 로컬에서 운영 복사본으로 먼저 실행해 본다.
- **정규화 규칙이 틀렸을 때**: 서로 다른 글이 같은 글로 묶이면 저장이 막힌다. 의미 있는 파라미터는 남기는 쪽으로 보수적으로 둔다.
- **Java 마이그레이션**: 코드(`UrlNormalizer`)가 바뀌면 옛 마이그레이션 결과가 달라질 수 있다. 마이그레이션이 쓰는 규칙은 그 시점에 고정한다는 점을 코드 주석에 남긴다.

---

## 10. 완료 기준

1. 3장의 정규화 표가 모두 통과한다.
2. 같은 사용자가 같은 `url_key`를 두 번 저장할 수 없다(Service, DB 모두). 동시 저장도 1개만 성공한다.
3. 5장의 모든 엔드포인트가 8장의 계약 테스트를 통과한다.
4. 기존 Thymeleaf 테스트가 통과한다. 예외: `UserEventRecordingTest`는 같은 URL을 두 번 저장하던 부분의 주소만 바꿨다.
5. CI(`code-quality`)가 통과한다.
6. 운영 DB 백업 후 마이그레이션 순서가 문서에 있다.
7. README의 a-1 상태와 CLAUDE.md의 `url_key` 규칙이 갱신돼 있다.

---

## 11. 운영 배포 순서

1. 운영 DB를 백업한다.
2. 로컬에서 운영 DB 복사본으로 먼저 시작해 본다.
3. 문제없으면 새 jar를 배포한다. 시작할 때 Flyway(DB 변경 도구)가 V6~V8을 적용한다(기존 글의 키 채우기 포함). 정규화에 실패하는 글이 있으면 시작이 멈춘다.
4. 되돌릴 때: 옛 앱은 `url_key`를 몰라서 글을 저장할 수 없다(NOT NULL). 옛 앱으로 되돌리려면 `V8`의 NOT NULL을 먼저 푼다. 되돌렸다가 나중에 다시 새 앱을 올릴 때는, 빈(NULL) 키를 채우고 NOT NULL을 되살리는 **새 마이그레이션을 추가**한다(V7·V8은 다시 실행되지 않는다).

**배포 전에 운영 데이터에서 확인할 것**

- `url`이 비어 있거나(null) 정규화할 수 없는 글 → 있으면 V7에서 멈춘다.
- 같은 사용자의 글 중 `url_key`가 같은 것 → 있으면 V8에서 멈춘다. 이때 MySQL 에러 메시지에 **그 주소가 로그에 찍힌다.**
- `SELECT row_format FROM information_schema.tables WHERE table_name='article';` 결과가 `DYNAMIC` 또는 `COMPRESSED`여야 한다. 유니크 인덱스가 2,056바이트라 다른 형식이면 V8에서 멈춘다.

**마이그레이션이 실패했다면**

앱은 시작되지 않는다. Flyway CLI·플러그인이 없어서 `flyway repair`는 쓸 수 없고, SQL로 직접 복구한다.

1. V6이 만든 `url_key` 칸은 **지우지 않고 그대로 둔다.** (V6은 성공으로 기록돼 있어서 다시 실행되지 않는다. 지우면 V7이 칸을 못 찾는다)
2. 원인 데이터를 고친다. V7에서 멈췄으면 그 글의 `url`을 고친다. V8에서 멈췄으면(같은 키) 겹치는 글을 하나만 남긴다.
3. `DELETE FROM flyway_schema_history WHERE success = 0;` (실패 기록 지우기)
4. 다시 배포한다. V7은 키가 빈 글만 채우므로 다시 실행해도 안전하다.
