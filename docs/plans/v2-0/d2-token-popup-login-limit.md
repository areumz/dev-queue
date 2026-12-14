# v2-0d-2 토큰 원자적 소비, 팝업 소진 정책, 로그인 시도 제한 구현 계획

> 설계 문서: [docs/brainstorming/v2-0/d2-token-popup-login-limit-brainstorming.md](../../brainstorming/v2-0/d2-token-popup-login-limit-brainstorming.md)

**목표:** 같은 토큰을 동시에 쓰면 한 요청만 성공하고, 오늘의 팝업은 확인 버튼에서 소진되며, 폼 로그인은 성공 없이 5회 시도하면 6번째부터 10분간 잠긴다.

**방식:** DB 구조는 바꾸지 않는다(Flyway 파일 없음). 토큰은 조건부 `UPDATE`로, 로그인 제한은 `POST /login` 앞의 필터가 `ConcurrentHashMap.compute`로 세고 막는다. PR은 1개, Task 5개다.

**기술:** Java 25, Spring Boot 4.1.1, Spring Security(폼 로그인), Spring Data JPA, Testcontainers MySQL 8.0

## 공통 제약

- 브랜치: `feature/v2-0d2-token-popup-login-limit`(main에서 분기).
- TDD: 실패하는 테스트를 실행해 실패를 확인한 뒤 구현한다.
- 커밋은 사용자 승인 후 Task별로 한다. **실패하는 테스트 상태로는 커밋하지 않는다.** 메시지는 `feat:`, `fix:`, `docs:` 형식의 영어 소문자 요약이다.
- `V*.sql`을 추가하지 않는다. 엔티티도 바꾸지 않는다(`validate` 영향 없음).
- 비즈니스 로직은 Service에 둔다. Repository를 바꾸면 `repository/` 인터페이스, `jpa/` 어댑터, Spring Data 인터페이스, `memory/` 구현을 맞춘다.
- 컨트롤러·통합 테스트는 클래스에 `@IntegrationTest @Transactional`, 로그인은 `TestAuth.loginAs(user)`, POST에는 `.with(csrf())`. **동시 요청 테스트는 `@Transactional`을 붙이지 않는다**(실제로 커밋하고 `@AfterEach`에서 만든 사용자를 지운다).
- 로그인 제한 카운터는 Spring 컨텍스트 안의 싱글톤이라 테스트 사이에 남는다. 잠금 테스트는 **테스트마다 고유한 사용자명**을 쓴다.
- git worktree를 쓰지 않는다(코드판 계획과 `application-local.properties`가 gitignore).
- 검증은 Docker가 켜져 있어야 한다. 각 Task 끝에 `./gradlew checkstyleMain spotbugsMain test`. CI job 이름 `code-quality`는 바꾸지 않는다.

## 주의해서 볼 곳

1. **조건부 `UPDATE`는 영속성 컨텍스트를 비운다**(`clearAutomatically`). 그래서 `consume`을 **사용자를 읽기 전에** 부른다. 먼저 읽은 사용자 엔티티는 비워진 뒤 변경해도 저장되지 않는다. Task 1.
2. **토큰 소비 롤백은 `@Transactional` 테스트로 확인할 수 없다.** 테스트 트랜잭션이 서비스 트랜잭션을 감싸서 실제 롤백이 일어나지 않는다. 별도 비트랜잭션 테스트로 확인한다. 그래서 목(mock)을 쓰는 기존 `DuplicateViolationTest.verificationRaceBecomesDuplicateEmailAndKeepsTheToken`의 `verify(tokenService, never()).consume(any())`는 새 순서(소비가 먼저)에서 틀린 단언이 되므로 지우고 이름을 `verificationRaceBecomesDuplicateEmail`로 바꾼다. 토큰이 남는지는 `TokenConsumeCommitTest`가 확인한다. Task 1.
3. **`memorize`의 일찍 끝나는 분기(`ids`가 비었을 때)를 없앤다.** 그래야 체크 없이 눌러도 날짜가 찍힌다. 남의 단어가 섞이면 날짜를 찍기 전에 404가 난다. Task 2.
4. **필터를 `@Component`로 만들지 않는다.** 서블릿 컨테이너에도 자동 등록되어 Spring Security 필터 체인 밖(CSRF 검사 앞)에서 먼저 실행된다. `SecurityConfig`에서 `new`로 만들어 `addFilterBefore(…, UsernamePasswordAuthenticationFilter.class)`로만 넣는다. Task 4.
5. **성공 이벤트가 실제로 발행되는지 테스트로 확인한다**(4번 틀리고 성공한 뒤 다시 4번 틀려도 잠기지 않아야 한다). 이벤트가 안 오면 성공해도 횟수가 안 지워진다. Task 4.
6. **기존 로그인 테스트와 카운터의 간섭.** `LoginFlowTest` 등이 같은 사용자명으로 실패를 반복하면 잠길 수 있다. Task 4 끝의 전체 테스트가 잡는다.
7. **`SpotBugs 지적 대비`**: `ConcurrentHashMap` 값 객체가 불변이어야 `compute` 안에서 안전하다. 값은 `record`로 만든다. Task 3.

## 설계와 달라지거나 구체화한 곳

| 설계 | 계획 | 이유 |
| --- | --- | --- |
| `TokenService.consume(token)`을 "가져오기"로 | 이름·인자는 그대로, 반환은 `void`, 실패하면 `InvalidTokenException` | 기존 호출부와 테스트를 거의 안 바꾼다. |
| 소비를 변경 작업보다 먼저 | `findValid` 직후, `userRepository.findById`보다 먼저 | 주의 1번 |
| 성공 이벤트에서 `clear` | `AuthenticationSuccessEvent`의 인증이 `UsernamePasswordAuthenticationToken`일 때만 | Google 로그인은 건드리지 않는다. |
| 카운터 상한 | `LoginAttemptService.size()`를 패키지 공개로 두고 테스트가 쓴다 | 상한을 단위 테스트로 확인한다. |
| 토큰 소비 롤백 테스트 | `@Transactional` 없는 `TokenConsumeCommitTest`에 둔다 | 주의 2번 |
| 비어 있는 사용자명 | 세지 않고 통과(어차피 로그인 실패) | 설계 4-3 |
| 백로그 | 마지막에 `docs/v2/backlog.md`에 d-2 행 3개를 추가 | 설계 8장, 10장 6번 |

## 바뀌는 파일

| 파일 | 작업 | 역할 | Task |
| --- | --- | --- | --- |
| `repository/EmailTokenRepository.java`, `jpa/JpaEmailTokenRepository.java`, `jpa/SpringDataJpaEmailTokenRepository.java`, `memory/MemoryEmailTokenRepository.java` | 수정 | `markUsedIfOpen` 추가 | 1 |
| `service/TokenService.java` | 수정 | `consume`이 조건부로 가져온다 | 1 |
| `service/EmailVerificationService.java`, `PasswordResetService.java` | 수정 | 읽은 직후 소비 | 1 |
| `service/TokenServiceTest`, `repository/memory/MemoryEmailTokenRepositoryTest`, `service/DuplicateViolationTest` | 수정 | 소비 테스트, 틀려진 단언 정리 | 1 |
| `service/TokenConsumeCommitTest.java` | 생성 | 동시 소비, 롤백 시 토큰 보존 | 1 |
| `service/VocabularyService.java` | 수정 | 팝업 날짜를 `memorize`로 이동 | 2 |
| `controller/DailyPopupTest`, `service/DailyPopupTimezoneTest`, `controller/ArticleDeleteAndMemorizeTest` | 수정 | 새 팝업 규칙 | 2 |
| `auth/LoginAttemptService.java` | 생성 | 시도 횟수·잠금·정규화·상한 | 3 |
| `auth/LoginAttemptServiceTest.java` | 생성 | 단위·동시 20스레드 | 3 |
| `auth/LoginLockFilter.java`, `auth/LoginSuccessListener.java` | 생성 | 필터, 성공 시 지우기 | 4 |
| `config/SecurityConfig.java` | 수정 | 필터 등록 | 4 |
| `templates/login.html` | 수정 | `param.locked` 문구 | 4 |
| `service/PasswordResetService.java` | 수정 | 재설정 성공 시 `clear` | 4 |
| `controller/LoginLockTest.java`, `controller/LoginLockConcurrencyTest.java` | 생성 | 잠금 통합, 동시 20회 | 4 |
| `docs/brainstorming/v2-0/README.md`, `CLAUDE.md` | 수정 | 상태, 테스트 규칙 한 줄 | 5 |

## Task 순서

1. **토큰 원자적 소비:** 조건부 UPDATE, `consume`, 두 서비스 적용, 동시 소비·롤백 테스트.
2. **팝업 소진 시점 이동:** `takeTodayPopupWords`는 날짜를 안 찍고 `memorize`가 찍는다.
3. **`LoginAttemptService`:** `tryAttempt`/`clear`, 정규화, 만료, 상한, 동시 20스레드.
4. **필터·성공 리스너·화면·재설정 해제:** 잠금 통합 테스트와 동시 20회 요청.
5. **문서:** README, `CLAUDE.md`. 전체 검사.

## 배포 순서

DB 변경이 없다. 평소 방식대로 배포한다. 시작하면 로그인 카운터가 비어 있다.

1. 배포 후 로컬이 아니라 운영에서 직접 확인(선택): 틀린 비밀번호로 6번 시도해 잠금 문구가 나오는지, 비밀번호 찾기로 풀리는지.
2. 팝업: 확인을 안 누르고 새로고침하면 다시 뜨는지, 확인하면 사라지는지.

## 완료 기준

1. 같은 토큰으로 동시에 재설정·이메일 인증하면 한 요청만 성공한다. 변경이 실패하면 토큰은 쓰지 않은 상태로 남는다.
2. 팝업은 확인 버튼의 POST에서만 소진되고, 체크 없이 눌러도 소진된다. 확인 전 `GET`은 날짜를 바꾸지 않는다.
3. 성공 없이 5회 시도하면 6번째부터 10분간 `/login?locked`다. 동시에 20번 시도해도 통과는 5번을 넘지 않는다.
4. 대소문자·공백만 다른 사용자명은 같은 카운터를 쓴다. 없는 아이디도 같은 방식으로 잠긴다.
5. 비밀번호 재설정을 끝내면 잠금이 풀린다.
6. `./gradlew checkstyleMain spotbugsMain test`가 통과하고 CI(`code-quality`)가 통과한다.
7. README와 `CLAUDE.md`가 갱신돼 있다.
