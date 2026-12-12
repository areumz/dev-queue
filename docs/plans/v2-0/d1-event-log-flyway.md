# v2-0d-1 DB 변경 관리(Flyway)와 행동 기록 구현 계획

> 설계 문서: [docs/brainstorming/v2-0/d1-event-log-flyway-brainstorming.md](../../brainstorming/v2-0/d1-event-log-flyway-brainstorming.md)

**목표:** DB 구조 변경이 Flyway 파일로 관리되고, 삭제가 FK + `ON DELETE CASCADE`로 정리되며, 11종 행동이 `user_event`에 쌓인다.

**방식:** 구조는 `src/main/resources/db/migration`의 V1~V5만 바꾼다. `ddl-auto=validate`라서 엔티티와 SQL이 어긋나면 앱도 CI도 시작되지 않는다. 행동 기록은 서비스 메서드 안에서 같은 트랜잭션으로 `UserEventRecorder`가 저장한다. PR은 1개, Task 5개다.

**기술:** Java 25, Spring Boot 4.1.1, Flyway(`spring-boot-starter-flyway`, `flyway-mysql`), Spring Data JPA, Testcontainers MySQL 8.0

## 공통 제약

- 브랜치: `feature/v2-0d1-event-log-flyway`(main에서 분기).
- TDD: 실패하는 테스트를 실행해 실패를 확인한 뒤 구현한다.
- 커밋은 사용자 승인 후 Task별로 한다. **실패하는 테스트 상태로는 커밋하지 않는다.** 메시지는 `feat:`, `fix:`, `docs:` 형식의 영어 소문자 요약이다.
- 테이블 변경은 **마이그레이션 파일로만** 한다. 한 번 만든 `V*.sql`은 고치지 않는다(고치면 운영 DB의 기록과 어긋난다). 틀렸으면 새 번호를 만든다.
- 파일 하나에 DDL 문장 하나(V2~V5). V1만 여러 테이블을 가진다.
- `ddl-auto`는 모든 프로필에서 `validate`. `show-sql`은 기본 끔.
- 기록하지 않는 것: 목록 조회, 로그인, 마이페이지, 탈퇴, 글 삭제에 딸려 지워지는 단어, 남의 리소스 접근(404).
- 비즈니스 로직은 Service에 둔다. Repository를 추가하면 `repository/` 인터페이스, `jpa/` 어댑터, Spring Data 인터페이스, `memory/` 구현을 맞춘다.
- 컨트롤러·통합 테스트는 클래스에 `@IntegrationTest @Transactional`, 로그인은 `TestAuth.loginAs(user)`, POST에는 `.with(csrf())`.
- git worktree를 쓰지 않는다(코드판 계획과 `application-local.properties`가 gitignore).
- 검증은 Docker가 켜져 있어야 한다. 각 Task 끝에 `./gradlew checkstyleMain spotbugsMain test`. CI job 이름 `code-quality`는 바꾸지 않는다.

## 주의해서 볼 곳

1. **V1은 운영 구조와 같아야 한다.** 운영은 baseline으로 V1을 건너뛴다. 그래서 enum 칸은 Hibernate가 만든 대로 MySQL `ENUM(...)`으로 쓴다. 틀리면 `validate`가 잡는다. Task 1.
2. **`user_event.event_type`은 `VARCHAR`다.** 엔티티의 enum 필드는 `@JdbcTypeCode(SqlTypes.VARCHAR)`를 붙여야 `validate`가 `ENUM`을 기대하지 않는다. Task 3.
3. **서버·로컬 설정 파일의 `ddl-auto=update`가 `validate`를 덮어쓴다.** 프로필 파일이 `application.properties`보다 우선이다. 그래서 `.example`에서 지우고, 운영 서버와 내 로컬 파일에서도 지운다. Task 5, 배포 순서 8번.
4. **`TokenServiceTest`가 FK와 부딪힌다.** 없는 사용자 id(`1L`, `2L`)로 토큰을 저장한다. 실제 사용자를 저장하게 고친다. `DuplicateViolationTest`는 목(mock)이라 영향이 없다. Task 2.
5. **`UserEventRecorder.record`는 트랜잭션이 없으면 실패한다**(`MANDATORY`). Task 3, 4.
6. **상세 열람은 GET에서 INSERT를 한다.** `ArticleController.detail`이 `findMyArticle` 대신 새 서비스 메서드를 부른다. 남의 글이면 404이고 기록하지 않는다. Task 4.
7. **로컬 DB는 지우고 다시 만든다.** 지금 로컬 DB는 c-1 이후 앱을 켜지 않아 구조가 낡았다(이메일 칸, `email_token` 없음). Task 1.

## 설계와 달라지거나 구체화한 곳

| 설계 | 계획 | 이유 |
| --- | --- | --- |
| 이슈 3: `DuplicateViolationTest`도 확인 | 영향 없음. `TokenServiceTest`만 고친다 | 앞의 것은 목이라 DB를 쓰지 않는다. |
| 설정 정리: `show-sql` 제거 | `ddl-auto`도 서버·로컬 파일에서 제거하는 단계 추가 | 주의 3번 |
| `UserEventRecorder`가 같은 트랜잭션 | `@Transactional(propagation = MANDATORY)` | 트랜잭션 밖 호출을 막는다. |
| 기록 11종 | 코드 이름은 `UserEventType`의 상수 11개(설계 4-3과 같은 이름) | |
| 읽는 쪽 없음 | `findByUserIdOrderByIdAsc`는 **Spring Data 인터페이스에만** 두고 테스트가 쓴다 | 도메인 `UserEventRepository`는 `save`만. |

## 바뀌는 파일

| 파일 | 작업 | 역할 | Task |
| --- | --- | --- | --- |
| `build.gradle` | 수정 | Flyway 의존성 | 1 |
| `src/main/resources/db/migration/V1__baseline.sql` | 생성 | c-3 시점 전체 구조 | 1 |
| `application.properties`, `application-test.properties` | 수정 | `validate`, Flyway | 1 |
| `db/migration/V2~V4__*_fk.sql` | 생성 | FK 3개 + CASCADE | 2 |
| `service/TokenServiceTest` | 수정 | 실제 사용자 저장 | 2 |
| `db/migration/V5__user_event.sql` | 생성 | `user_event` | 3 |
| `domain/UserEvent.java`, `UserEventType.java` | 생성 | 엔티티, 11종 | 3 |
| `repository/UserEventRepository.java` + `jpa/` + `memory/` | 생성 | 저장 | 3 |
| `service/UserEventRecorder.java` | 생성 | 기록 | 3 |
| `service/ArticleService.java`, `VocabularyService.java` | 수정 | 기록 11곳, 열람 메서드 | 4 |
| `controller/ArticleController.java` | 수정 | 상세가 열람 메서드 사용 | 4 |
| `DailyPopupTimezoneTest` | 수정 | 생성자 인자 추가 | 4 |
| `application-local.properties.example`, `templates/privacy.html`, `CLAUDE.md`, ADR 0005, README | 수정·생성 | 설정·문구·문서 | 5 |

## Task 순서

1. **Flyway와 V1, 설정 전환:** 의존성, `V1__baseline.sql`, `validate`, 테스트가 Flyway 구조를 쓰게. 기존 테스트가 그대로 통과한다.
2. **FK 3개(V2~V4):** CASCADE 테스트, `TokenServiceTest` 수정.
3. **`user_event` 기반(V5):** 엔티티, 저장소, `UserEventRecorder`, 사용자·글 삭제와의 관계 테스트.
4. **기록 11곳:** 지점마다 실패하는 테스트부터. 남의 글 404, 토글 상태, 롤백 테스트.
5. **설정·문서·방침:** `.example`, 개인정보처리방침, `CLAUDE.md`, ADR, README.

## 배포 순서 (운영 DB)

전제: c-3 SQL이 운영에 적용된 상태(완료).

1. **RDS 스냅샷** (앱이 아직 쓰는 중이다)
2. `SHOW CREATE TABLE`로 `user`, `article`, `vocabulary`, `email_token` 확인. V1과 다르면(예: `is_read`의 NULL 허용) **V1을 운영에 맞춰 고친 뒤** 배포한다.
3. 고아 행 조회(설계 4-5의 SQL 3개)
4. 고아 행 정리: 결과를 눈으로 확인한 뒤 단어 → 글 → 토큰 순으로 `DELETE`. `article.user_id`가 NULL인 글은 직접 판단
5. **앱 중지**
6. **고아 행 조회를 한 번 더**(3번의 SQL 3개). 중지 전에 새 고아 행이 생겼을 수 있다. 결과가 비어야 한다.
7. **RDS 스냅샷을 한 번 더**(앱이 멈춘 뒤 상태)
8. 서버 설정에서 `ddl-auto`, `show-sql` 제거. 파일만 보지 말고 환경 변수(`SPRING_JPA_HIBERNATE_DDL_AUTO`, `SPRING_JPA_SHOW_SQL`)와 서비스 유닛·시작 스크립트의 `-D` JVM 인자도 확인한다(`grep -rn "ddl-auto\|show-sql" ~`는 파일만 찾는다). `~/application.properties`에 `spring.flyway.baseline-on-migrate=true`, `spring.flyway.baseline-version=1` 추가
9. 새 버전 배포. 시작할 때 V2~V5가 실행된다.
10. 확인: `SELECT version, success FROM flyway_schema_history;`(V1 baseline + V2~V5), `SHOW CREATE TABLE`, 시작 로그
11. 8번의 baseline 두 줄 제거
12. 테스트 계정으로 글 저장·열람·삭제 → `user_event` 행 확인, 탈퇴 → 행 삭제 확인
13. **마이그레이션이 중간에 실패했다면:** 앱은 시작되지 않는다. Flyway CLI·Gradle 플러그인이 없고 Spring Boot가 `repair`를 실행하지 않으므로 직접 복구한다. 반쯤 적용된 변경이 있으면 손으로 되돌리고, 원인(예: 남은 고아 행)을 고친 뒤 `DELETE FROM flyway_schema_history WHERE success = 0;` 하고 재배포한다. 또는 스냅샷으로 복원한다. V2 뒤에 V3이 실패한 경우 V2의 FK는 남아 있어도 괜찮다(이전 jar도 그 구조로 동작한다).

로컬 DB: 데이터베이스를 지우고 다시 만든 뒤(`DROP DATABASE devqueue; CREATE DATABASE devqueue;`) 앱을 켜면 Flyway가 V1~V5를 만든다.

## 완료 기준

1. 빈 DB에서 V1~V5가 실행되고 `validate`로 시작된다.
2. FK 3개와 CASCADE가 동작한다. 사용자 삭제 시 글·단어·토큰·`user_event`가 지워지고, 글 삭제 시 `user_event`는 남는다.
3. 11종이 기록되고 남의 리소스 접근은 기록되지 않는다. 기록이 실패하면 원래 작업도 롤백된다.
4. `./gradlew checkstyleMain spotbugsMain test`가 통과하고 CI(`code-quality`)가 통과한다.
5. 운영 DB가 baseline으로 편입돼 `flyway_schema_history`에 V2~V5가 있다.
6. 설정·방침·`CLAUDE.md`·ADR·README가 갱신돼 있다.
