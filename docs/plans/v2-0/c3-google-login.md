# v2-0c-3 Google 로그인 구현 계획

> 설계 문서: [docs/brainstorming/v2-0/c3-google-login-brainstorming.md](../../brainstorming/v2-0/c3-google-login-brainstorming.md)

**목표:** Google 계정으로 가입·로그인할 수 있고, 기존 계정과는 비밀번호를 확인한 뒤에만 연결된다.

**방식:** Google과 주고받는 일은 Spring Security OAuth2 Client가 한다. 우리는 "이 사람이 어느 계정인가"만 정한다. **로그인이 허용될 때만** 사용자 객체를 돌려주고, 연결이 필요하거나 거절이면 예외를 던진다. 그래서 반쯤 로그인된 상태가 생기지 않는다. Google 로그인 사용자도 `LoginUser`의 하위 타입이라 글·단어 화면 코드는 그대로다. PR은 1개, Task 4개다.

**기술:** Java 25, Spring Boot 4.1.1, Spring Security 7.1.1, `spring-boot-starter-security-oauth2-client`, Spring Data JPA, Testcontainers MySQL

## 공통 제약

- 브랜치: `feature/v2-0c3-google-login`(main에서 분기).
- TDD: 실패하는 테스트를 실행해 실패를 확인한 뒤 구현한다.
- 커밋은 사용자 승인 후 Task별로 한다. **실패하는 테스트 상태로는 커밋하지 않는다.**
- 테이블 변경은 `user.google_sub`, `user.verified_email` 칸과 유니크 제약 3개(`uk_user_username`, `uk_user_google_sub`, `uk_user_verified_email`)뿐이다. `ddl-auto`, `show-sql`, Flyway는 건드리지 않는다.
- client secret은 저장소에 넣지 않는다. `application.properties`에는 `${GOOGLE_CLIENT_ID}`, `${GOOGLE_CLIENT_SECRET}` 자리만 둔다. 값이 없으면 앱이 시작되지 않는다.
- 로그인 없이 새로 여는 경로는 `/oauth2/authorization/google`, `/login/oauth2/code/google`, `/oauth/link`, `/privacy` 네 개뿐이다. 모든 POST는 CSRF가 필요하다.
- 비밀번호, 토큰, 이메일, Google 번호(`sub`)는 로그에 남기지 않는다.
- 비즈니스 로직은 Service에 둔다. Repository에 메서드를 추가하면 인터페이스, `jpa/` 어댑터, Spring Data 인터페이스, `memory/` 구현을 맞춘다.
- git worktree를 쓰지 않는다. 코드판 계획과 `application-local.properties`가 gitignore라서 worktree에 없다.
- CI job 이름 `code-quality`를 바꾸지 않는다. 마지막에 `./gradlew checkstyleMain spotbugsMain test`가 통과해야 한다(Docker 필요).

## 주의해서 볼 곳

1. **로그인 상태를 만들기 전에 판단한다.** Spring은 Google 로그인이 성공하면 바로 로그인 상태를 저장한다. "성공한 뒤에 되돌리기"는 하나라도 빠뜨리면 연결 전에 로그인된다. 판단을 사용자 조회 단계(`OidcUserService`)에 넣고, 허용이 아니면 예외를 던진다. Task 3.
2. **`@Transactional`과 제약 위반.** 트랜잭션 안에서 저장이 거절되면, 예외를 잡아도 트랜잭션은 "되돌리기 전용"이 되어 마지막에 다시 실패한다. 가입, Google 첫 로그인, 연결 서비스에는 붙이지 않고, 이메일 인증은 잡은 예외를 다시 던져 되돌린다. Task 1, 3, 4.
3. **`saveAndFlush`.** JPA는 변경을 나중에 몰아서 DB에 보낸다. 제약 위반을 그 자리에서 알려면 바로 보내야 한다. Task 1.
4. **기존 테스트 하나가 새 제약과 부딪힌다.** "같은 인증 이메일 계정이 2개면 메일을 안 보낸다"는 이제 DB에 만들 수 없다. DB 없는 단위 테스트로 옮긴다. Task 1.
5. **인증 테스트가 GET에서 POST로 바뀐다.** `EmailVerificationTest`, `PasswordResetTest`를 고친다. Task 1.
6. **안내 메일 폭탄.** 비밀번호 없는 계정의 안내 메일도 재설정 토큰 발급(시간당 3회)을 거친다. 토큰은 메일에 넣지 않고, 재설정은 항상 거절한다. Task 2.
7. **연결 성공 때 세션을 새로 만든다.** 직접 로그인시키는 코드라 Spring이 해주던 세션 ID 교체와 CSRF 토큰 교체를 손으로 한다(세션 고정 공격 방지). Task 4.
8. **시도 횟수는 비밀번호 확인 전에 센다.** 동시에 여러 번 보내도 5번을 넘지 못하게. Task 4.
9. **운영 DB는 SQL을 직접 실행한다.** 설계 7장 순서를 따른다. 앱을 멈춘 상태에서 해야 한다.

## 설계와 달라지거나 구체화한 곳

| 설계                                     | 계획                                                                            | 이유                                                                                                        |
| ---------------------------------------- | ------------------------------------------------------------------------------- | ----------------------------------------------------------------------------------------------------------- |
| "연결하지 않고 아이디로 로그인" **링크** | 같은 문구의 **버튼**(`POST /oauth/link`, `cancel`)                              | 대기를 지우는 변경이라 POST로 보내 CSRF 보호를 받는다(GET은 외부에서 불러 대기를 지울 수 있다. 피해는 작다) |
| `google_sub`는 Task 3                    | 칸과 제약은 **Task 1**에서 한 번에                                              | 유니크 제약 3개를 한곳에서 만들고 테스트한다                                                                |
| (없음)                                   | Task 3까지는 연결이 필요한 경우에 "연결할 수 없어요" 안내, Task 4에서 연결 화면 | Task마다 동작하는 상태를 유지한다                                                                           |
| 세션 ID 새로 발급                        | CSRF 토큰도 새로 발급                                                           | 같은 목적(세션 고정 방지)                                                                                   |

## 바뀌는 파일

| 파일                                                                                                                                | 작업      | 역할                                                                   | Task |
| ----------------------------------------------------------------------------------------------------------------------------------- | --------- | ---------------------------------------------------------------------- | ---- |
| `domain/User.java`                                                                                                                  | 수정      | `googleSub`, `verifiedEmail`, 유니크 제약, `hasPassword`, `fromGoogle` | 1, 3 |
| `repository/UserRepository.java` + `jpa/` + `memory/`                                                                               | 수정      | `saveAndFlush`, `findByGoogleSub`                                      | 1, 3 |
| `service/UserService.java`                                                                                                          | 수정      | 가입 위반 안내, 비밀번호 없는 계정의 변경·탈퇴                         | 1, 2 |
| `service/EmailVerificationService.java`, `controller/EmailVerificationController.java`                                              | 수정      | GET 확인 화면, POST 인증, 위반 안내                                    | 1    |
| `templates/verifyEmail.html`                                                                                                        | 생성      | "인증하기" 화면                                                        | 1    |
| `auth/LoginUserDetailsService.java`                                                                                                 | 수정      | 비밀번호 없는 계정은 아이디 로그인 실패                                | 2    |
| `exception/WrongConfirmPhraseException.java`                                                                                        | 생성      | 확인 문구 불일치                                                       | 2    |
| `service/PasswordResetService.java`                                                                                                 | 수정      | Google 안내 메일, 재설정 거절                                          | 2    |
| `controller/MyPageController.java`, `templates/mypage.html`, `withdraw.html`                                                        | 수정      | 메뉴 숨김, 확인 문구, 연결 표시                                        | 2, 4 |
| `build.gradle`, `application.properties`, 로컬 예시, 테스트 설정, `CLAUDE.md`                                                       | 수정      | 의존성과 Google 설정                                                   | 3    |
| `config/GoogleClientConfig.java`                                                                                                    | 생성      | 값이 없으면 시작 실패                                                  | 3    |
| `service/GoogleAccountService.java`                                                                                                 | 생성      | 어느 계정인지 판단(설계 4-1)                                           | 3    |
| `auth/GoogleOidcUserService.java`, `GoogleLoginUser.java`, 예외 2개, `GoogleLoginFailureHandler.java`                               | 생성      | Spring과 판단 서비스 연결, 실패 안내                                   | 3, 4 |
| `controller/GoogleLoginMessages.java`, `UserController.java`, `templates/login.html`, `signup.html`                                 | 생성·수정 | 버튼과 안내                                                            | 3, 4 |
| `config/SecurityConfig.java`                                                                                                        | 수정      | Google 로그인, 공개 경로                                               | 3, 4 |
| `auth/PendingGoogleLink.java`, `service/AccountLinkService.java`, `controller/OAuthLinkController.java`, `templates/oauthLink.html` | 생성      | 계정 연결                                                              | 4    |
| `templates/privacy.html`, `controller/HomeController.java`                                                                          | 생성·수정 | 개인정보처리방침                                                       | 4    |
| README, 설계 문서                                                                                                                   | 수정      | 상태 갱신                                                              | 4    |
| 테스트                                                                                                                              | 생성·수정 | Task별 아래 참고                                                       | 1~4  |

---

## Task 1: 중복 방지와 인증 POST

**해결하는 문제:** 설계 이슈 1(자동 인증), 이슈 3(동시 중복)

- [ ] 실패하는 테스트:
  - 같은 아이디, 같은 인증 이메일, 같은 Google 번호는 DB가 거절한다. 미인증 계정은 같은 이메일을 여러 개 가질 수 있다.
  - 인증하면 `verified_email`이 채워지고, 이메일을 바꾸면 비워진다.
  - 동시에 들어와 DB가 거절하면 "이미 존재하는 아이디", "이미 다른 계정에서 인증된 이메일" 안내가 된다(가짜 저장소 단위 테스트).
  - 링크를 열면(GET) 계정 이름과 주의 문구만 보이고 아무것도 안 바뀐다. 버튼(POST)을 눌러야 인증된다. CSRF 없으면 403.
- [ ] 실패 확인.
- [ ] `User`에 칸 2개, 유니크 제약 3개, `hasPassword`, `linkGoogle`.
- [ ] `UserRepository.saveAndFlush`, 가입·인증의 제약 위반 처리.
- [ ] `GET /verify-email`(확인 화면) + `POST /verify-email`(인증). 메일 문구를 "버튼을 눌러"로.
- [ ] 기존 테스트 수정(GET→POST, 인증 계정 2개 테스트를 단위 테스트로 이동).
- [ ] 전체 검증, 커밋(사용자 승인 후)

## Task 2: 비밀번호 없는 계정

**해결하는 문제:** 설계 이슈 2, 이슈 4, 4-4

- [ ] 실패하는 테스트:
  - 아이디 로그인은 틀린 비밀번호와 같은 실패.
  - 비밀번호 변경은 GET·POST 모두 404, 마이페이지에 메뉴와 자동 생성 아이디가 안 보인다.
  - 비밀번호 찾기는 링크 없는 "Google로 로그인" 메일, 1시간 3번까지.
  - 재설정 토큰이 있어도 비밀번호를 만들 수 없다.
  - 탈퇴 화면은 확인 문구를 묻고, `탈퇴합니다`만 통과한다. 비밀번호 계정은 문구로 탈퇴할 수 없다.
- [ ] 실패 확인.
- [ ] `LoginUserDetailsService`, `UserService`(`requirePasswordUser`, `withdraw`), `PasswordResetService`, `MyPageController`, 화면 2개.
- [ ] 전체 검증, 커밋(사용자 승인 후)

## Task 3 시작 전 준비 (직접)

- [ ] 설계 7장의 Google 콘솔 등록: 로컬용 클라이언트, 테스트 사용자.
- [ ] **DuckDNS 도메인이 승인된 도메인으로 저장되는지** 확인하고 결과를 설계 문서에 적는다. 거절되면 대안을 정한다.
- [ ] 로컬용 client id/secret을 `application-local.properties`에 넣는다.

## Task 3: Google 로그인

**해결하는 문제:** 설계 4-1, 4-6, 이슈 5

- [ ] 실패하는 테스트:
  - 설정: client id/secret이 없거나 비었거나 `${...}` 그대로면 시작 실패. `application.properties`에는 자리만 있다.
  - 판단 표의 모든 줄(연결된 번호, 미인증 이메일, 연결 필요, 연결 불가 2가지, 미인증 계정만 있으면 새 계정, 새 계정의 값, 닉네임 기본값·255자).
  - 동시에 첫 로그인 2번이면 "다시 시도".
  - 허용일 때만 `LoginUser`가 만들어지고, 연결·거절은 예외.
  - 버튼이 Google로 보내며 리디렉션 주소가 `app.base-url` 기준이다. 우리가 시작하지 않은 응답은 실패 안내. Google 로그인 사용자가 마이페이지·글 목록을 쓸 수 있다.
- [ ] 실패 확인.
- [ ] 의존성, 설정, `GoogleClientConfig`.
- [ ] `findByGoogleSub`, `User.fromGoogle`, `GoogleAccountService`.
- [ ] `GoogleOidcUserService`, `GoogleLoginUser`, 예외 2개, 실패 처리기, `SecurityConfig`.
- [ ] 로그인·가입 화면의 버튼과 안내 문구.
- [ ] 전체 검증.
- [ ] (사람) 로컬 DB에 설계 7장 SQL 적용 후 실제 Google 로그인 확인.
- [ ] 커밋(사용자 승인 후)

## Task 4: 계정 연결과 마무리

**해결하는 문제:** 설계 이슈 1(연결 비밀번호), 4-2

- [ ] 실패하는 테스트:
  - 연결이 필요하면 로그인하지 않고 대기만 만든 뒤 `/oauth/link`로.
  - 화면에 계정 아이디, 비밀번호 찾기, 나가기 버튼. 화면을 여는 것만으로는 로그인되지 않는다.
  - 맞는 비밀번호: 연결, 로그인, 세션 ID 변경. 틀리면 연결 안 됨.
  - 5번째 틀리면 대기 삭제, 10분 지나면 만료, 대기 없이 접근하면 로그인 화면.
  - 나가기 버튼은 대기만 지운다. 저장 직전에 조건이 바뀌었으면 거절. 다른 계정이 이미 쓰는 Google이면 "다시 시도".
  - CSRF 없으면 403. `/privacy`는 비로그인으로 열리고 `/mypage`는 여전히 로그인 필요.
- [ ] 실패 확인.
- [ ] `PendingGoogleLink`, `AccountLinkService`, `OAuthLinkController`, 화면, 실패 처리기 갱신.
- [ ] 마이페이지 연결 표시, `/privacy`, 로그인 화면 링크, 공개 경로 추가.
- [ ] README와 설계 문서 갱신.
- [ ] 전체 검증: `./gradlew checkstyleMain spotbugsMain test`. 커밋(사용자 승인 후)

---

## 끝난 뒤

- 전체 브랜치 최종 리뷰 → 수정 → Task별 수정 파일과 목적 보고 → 검토 후 커밋·푸시·PR(본문은 PR #19 형식).
- **배포(직접):** 설계 7장 순서. 구조·중복 확인 → 백업 → 앱 중지 → SQL → `~/application.properties`(권한 600) → 배포 → 제약 확인 → 로그인 확인 → Google 게시 상태 전환.
- PR 본문에 적을 것: 개선 전후, Task별 변경, 주요 결정(Google만, 비밀번호 확인 연결, 새 계정 규칙, 비밀번호 없는 계정, 유니크 제약), 겪은 이슈, 배포 시 주의(SQL 직접 실행, 앱 중지, 설정 없으면 시작 실패, 되돌리면 Google 가입자 로그인 불가), 알려진 한계(설계 3장).
- 이후 사이클로 넘기는 것: 설계 8장.
