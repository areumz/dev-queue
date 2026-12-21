# v2-1 a-2 계정 API 구현 계획

설계: [a2-account-api-brainstorming.md](../../brainstorming/v2-1/a2-account-api-brainstorming.md)

## 목표

화면(Thymeleaf)으로만 되던 계정 기능을 JSON API로도 쓸 수 있게 한다. 로그인, 가입, 이메일 인증, 비밀번호 재설정, 마이페이지, 탈퇴, Google 연결하기. 기존 화면은 그대로 둔다. DB 변경 없음.

## 접근

- 비즈니스 로직은 기존 Service를 그대로 쓴다. 새 컨트롤러는 `controller/api/`에서 JSON만 주고받는다.
- 로그인만 새 필터(`POST /api/login`)가 필요하다. Spring의 `UsernamePasswordAuthenticationFilter`를 상속해 세션·인증 처리를 재사용한다.
- Google 연결은 세션에 "연결 의도"를 저장하고, 기존 Google 로그인 흐름이 그 의도를 보고 연결 모드로 동작한다.

## 공통 제약

- 커밋은 Task마다 사용자 승인 후에 한다. 브랜치는 `feature/v2-1a2-account-api` (main에서 분기).
- 오류 응답은 `{code, message}`. 새 코드: `INVALID_CREDENTIALS`(401), `LOGIN_LOCKED`(429), `DUPLICATE_USERNAME`(409), `DUPLICATE_EMAIL`(409), `INVALID_TOKEN`(400), `WRONG_PASSWORD`(400), `WRONG_CONFIRM_PHRASE`(400), `EMAIL_NOT_VERIFIED`(409), `ALREADY_LINKED`(409).
- 틀린 현재 비밀번호는 401이 아니라 400 `WRONG_PASSWORD`.
- 응답에 `userId`를 넣지 않는다(로그인·가입 응답의 `id`는 본인 것이라 예외).
- 로그인 실패는 항상 같은 401. 잠금 키는 `LoginAttemptService`가 정규화한다(필터는 원본 아이디를 넘긴다).
- `/login`과 `/api/login`은 같은 실패 카운터를 쓴다.
- 기존 Thymeleaf 테스트가 전부 통과해야 한다. Flyway 변경 없음.
- 사용자 행동은 기존 Service가 `UserEventRecorder`로 기록한다. 새로 추가한 Service 메서드도 같다.

## 주의해서 볼 곳

- 로그인 필터: 세션 고정 방지(세션 ID 교체), CSRF 토큰 교체, 보안 컨텍스트 저장을 직접 연결해야 한다. 테스트로 증명한다.
- Google 연결: 실패해도 로그아웃되면 안 된다. 의도는 성공 핸들러·실패 핸들러가 읽고 지운다(`GoogleOidcUserService`는 지우지 않는다).
- 비밀번호 없는 계정(Google 전용): 비밀번호 변경은 404, 탈퇴는 확인 문구.
- 이메일 재설정 요청은 이메일이 있든 없든 항상 202.

## Task 순서

| # | 내용 | 결과 |
|---|------|------|
| 1 | 오류 코드·핸들러 매핑, `GET /api/me` 확장, `PUT /api/me` | 내 정보 조회·수정 |
| 2 | `POST /api/login`(JSON 필터, 잠금), `POST /api/logout`, permitAll | 로그인·로그아웃 |
| 3 | `POST /api/signup` | 가입 |
| 4 | 이메일 인증(GET/POST/재발송), 비밀번호 재설정(요청/GET/POST) | 메일 기반 흐름 |
| 5 | `PUT /api/me/password`, `POST /api/me/withdraw` | 비밀번호 변경·탈퇴 |
| 6 | Google 연결(`POST /api/me/google/link`, 연결 모드, 성공/실패 핸들러) | Google 연결하기 |
| 7 | 문서(README 상태, CLAUDE.md 세션 규칙 예외, backlog) | 문서 |

Task 6이 가장 위험하다(OAuth 흐름과 로그인 유지). 나머지는 기존 Service 호출이 대부분이다.

## 배포 시 주의

- DB 변경 없음. 새 jar로 교체만 하면 된다.
- 프론트(b)가 나오기 전까지 새 API를 부르는 화면은 없다. Google 연결 버튼도 마이페이지(Thymeleaf)에 없어 API 테스트로만 확인된다.

## 파일

구현자용 상세 계획은 `a2-account-api.code.md`(git 무시, 로컬 전용).
