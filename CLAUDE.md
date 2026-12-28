# DevQueue

개발 문서·영상 링크를 카테고리별로 저장하는 읽을거리 큐 + 단어장. 하루 한 번 안 외운 단어 3개를 팝업으로 복습한다.

## 스택

Java 25, Spring Boot 4.1.1, Thymeleaf(SSR), Spring Data JPA, MySQL 8. 인증은 Spring Security 폼 로그인 + BCrypt(세션에는 로그인 사용자 객체만 저장: 폼 로그인은 `LoginUser`, Google 로그인은 ID 토큰 클레임을 담은 `GoogleLoginUser`. Google 연결 대기(`PendingGoogleLink`), 로그인 후 연결하기 의도(`GoogleLinkIntent`, 10분)와 Google 토큰도 세션에만 둔다).

DB 구조는 Flyway(`src/main/resources/db/migration`)로만 바꾼다. 만든 `V*.sql`은 고치지 않고 새 번호를 추가한다. `ddl-auto=validate`.

## 명령어

- 테스트: `./gradlew test` (**Docker가 켜져 있어야 한다.** Testcontainers가 MySQL 8 컨테이너를 띄운다)
- CI와 같은 검사: `./gradlew checkstyleMain spotbugsMain test`
- 실행: `./gradlew bootRun` (`src/main/resources/application-local.properties` 필요, `.example` 파일 참고) (app.mail.enabled와 app.base-url이 없으면 앱이 시작되지 않는다. 로컬은 false와 http://localhost:8080) (Google client id/secret도 없으면 시작되지 않는다. 로컬은 아무 값이나 가능) (로컬 DB는 Flyway가 만든다. 구조가 낡았으면 DB를 지우고 다시 시작)
- 프론트 검사: `cd frontend && npm run check` (eslint, tsc, vitest, next build. Docker는 필요 없다)
- JDK는 설치하지 않아도 된다. Gradle이 Java 25를 `~/.gradle/jdks`에 받는다.

## 프로필

- 실행: `local,jpa` (`application.properties`에 고정)
- 테스트: `test,jpa` (`@IntegrationTest`가 덮어쓴다. 테스트는 로컬 DB에 절대 붙지 않는다)
- `memory` 프로필의 Memory*Repository는 v1 학습용으로 남아 있다.

## 테스트 작성 규칙

- TDD: 실패하는 테스트 → 실패 확인 → 최소 구현 → 통과 확인.
- 컨트롤러·통합 테스트는 클래스에 `@IntegrationTest @Transactional`을 붙인다. `@Transactional`이 테스트마다 DB를 되돌린다.
- 로그인한 사용자는 `TestAuth.loginAs(user)`로 흉내 낸다(`.with(...)`).
- POST 요청에는 `.with(csrf())`를 붙인다.
- 남의 리소스 접근 테스트는 404를 기대한다.
- 로그인 잠금 카운터(`LoginAttemptService`)는 컨텍스트 안에 남으므로 폼 로그인을 반복 실패시키는 테스트는 고유한 사용자명을 쓴다.
- 동시 요청 테스트는 `@Transactional` 없이 실제로 커밋한다. DB에 쓴 데이터는 `@AfterEach`에서 지운다.
- `/api` 테스트는 `@IntegrationTest @Transactional`, `loginAs`, 쓰기에 `.with(csrf())`. 응답에 `userId`가 없음을 확인한다.
- 예시: `src/test/java/com/areumz/devqueue/controller/ArticleControllerTest.java`

## 코드 규칙

- Controller에 비즈니스 로직을 두지 않는다. Service에 둔다.
- 사용자 행동(저장·열람·읽음·단어 변경)이 일어나는 서비스 메서드는 `UserEventRecorder`로 기록한다.
- Repository는 `repository/` 인터페이스 + `repository/jpa/` 구현 구조를 유지한다.
- 외부 API(LLM, 분류, 크롤링)는 인터페이스 뒤에 숨긴다.
- Checkstyle(`config/checkstyle/checkstyle.xml`)과 SpotBugs가 CI에서 실패하면 머지할 수 없다.
- SpotBugs 경고를 제외할 때는 `config/spotbugs/exclude.xml`에 이유를 주석으로 단다.
- URL 정규화 규칙은 `UrlNormalizer`가 정의한다(설계 `v2-1/a1` 3장). `url_key`는 `Article`이 `url`에서 계산하며 직접 쓰지 않는다.

## 보안 규칙

- 모든 리소스 접근(조회·수정·삭제)에서 로그인 사용자의 소유권을 검증한다.
- 사용자가 입력한 URL은 http/https만 허용한다.
- `/api`는 로그인 안 됨 401·CSRF 실패 403·남의 리소스 404를 JSON으로 돌려준다. 쓰기 요청의 CSRF 토큰은 `GET /api/csrf`로 받는다. 계정 API 오류 코드: `INVALID_CREDENTIALS` 401, `LOGIN_LOCKED` 429, `DUPLICATE_USERNAME`·`DUPLICATE_EMAIL`·`EMAIL_NOT_VERIFIED`·`ALREADY_LINKED` 409, `INVALID_TOKEN`·`WRONG_PASSWORD`·`WRONG_CONFIRM_PHRASE` 400(현재 비밀번호 틀림도 401이 아니라 400). 로그인·로그아웃·탈퇴 뒤에는 CSRF 토큰이 바뀌니 `GET /api/csrf`를 다시 받는다.

## 워크플로

- superpowers 사이클: 브레인스토밍 → 설계 승인 → 계획 → 구현 → 머지.
- 사람이 결정하는 지점: 설계 승인, 주요 결정, 커밋 승인, PR 최종 리뷰와 머지.
- 작업은 main에서 분기한 feature 브랜치에서 한다. main에 직접 커밋하지 않는다.
- 사용자가 승인하기 전에는 커밋하지 않는다. 구현 중 커밋 시점은 각 계획 문서의 "공통 제약"을 따른다.
- main은 PR + CI(`code-quality`) 통과로만 머지된다. CI job 이름을 바꾸지 않는다.
- 프론트 설계는 데이터 흐름을 먼저 정한다: 서버 데이터를 어디서 받는지, 로딩·오류·다시 시도·낡은 응답을 어디서 처리하는지, 화면끼리 나눠 쓰는 데이터가 있는지. 라이브러리를 쓰든 안 쓰든 이유를 한 줄 적는다.
- 여러 Task가 같은 패턴을 반복해 쓰게 되면(서버 데이터 받기, 폼 검사, 상태 되돌리기 등) 계획에서 한 곳에 먼저 만들고 모든 Task가 그것을 쓰게 한다.
- 설계를 시작할 때 "이 설계에서 정하지 않았지만 나중에 비용이 커질 결정이 뭐가 있나"를 확인한다.

## 참고 문서

- v2 설계: `docs/brainstorming/`
- 구현 계획: `docs/plans/`
- 결정 기록(ADR): `docs/decisions/`
- 프론트(Next.js 정적 export): `frontend/`, 배포는 `docs/deploy/nginx-frontend.md`
- v1 설계 기록: `rpi/article-vocab-tracker/` (수정하지 않는다)
