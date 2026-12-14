# v2-0 기반 작업 개요

v2 기능(API 분리, 확장 프로그램, 추천)을 올리기 전에 바닥을 다지는 단계다.
한 사이클로는 너무 커서 여러 개로 나눴다. 각 사이클은 브레인스토밍 → 설계 승인 → 계획 → 구현 → 머지를 따로 돈다.

| 순서 | 사이클 | 목표 | 상태 |
|---|---|---|---|
| a | [테스트 기반](a-test-foundation-brainstorming.md) | 외부 DB 없이 테스트가 돌고, CI가 실패한 PR을 막는다 | 완료 (PR #15) |
| b | [버그·보안 수정 + 최소 Spring Security](b-security-fixes-brainstorming.md) | 브리프 1장 수정. IDOR 재현 테스트가 첫 작업 | 완료 (PR #16, #17) |
| c-1 | [마이페이지](c1-mypage-brainstorming.md) | 정보 수정, 비밀번호 변경, 탈퇴, 이메일 칸 추가. 닉네임을 바꾸면 세션의 `LoginUser`도 같이 갱신 | 완료 (PR #18) |
| c-2 | [비밀번호 찾기·이메일 인증](c2-password-reset-brainstorming.md) | 메일 발송, 만료되는 1회용 토큰, 이메일 소유 확인. 인증된 이메일만 유일 | 완료 (PR #19) |
| c-3 | [Google 로그인](c3-google-login-brainstorming.md) | OAuth2 Client(Google만, 학습 목적). 계정 연결, 비밀번호 없는 계정, 유니크 제약 | 완료 (PR #20) |
| d-1 | [DB 변경 관리·행동 기록](d1-event-log-flyway-brainstorming.md) | Flyway 도입(c-3 SQL이 첫 기록), `ddl-auto=validate`, FK + `ON DELETE CASCADE`, `user_event` 11종 기록 | 완료 (PR #21). [계획](../../plans/v2-0/d1-event-log-flyway.md) |
| d-2 | [토큰·팝업·로그인 제한](d2-token-popup-login-limit-brainstorming.md) | 토큰 원자적 소비, 팝업은 확인 버튼에서 소진, 비밀번호 로그인 5회 실패 시 10분 잠금 | 구현 완료, PR 리뷰 대기. [계획](../../plans/v2-0/d2-token-popup-login-limit.md) |

나중에 볼 항목은 [v2 백로그](../../v2/backlog.md)에 모은다.

## 순서를 이렇게 정한 이유

- **a가 맨 앞**: superpowers는 TDD가 전제다. 테스트를 돌릴 수 없으면 b부터 막힌다.
- **최소 Spring Security를 b에 넣음**: CSRF 방어를 직접 만들면 c에서 Security를 넣을 때 전부 버린다. c까지 미루면 그동안 보안 구멍이 열려 있다. 그래서 로그인 체크, CSRF, 세션 ID 재발급만 b로 당기고, 마이페이지·비밀번호 찾기·SNS 로그인은 c에 남긴다.
- **IDOR 재현 테스트를 a가 아닌 b에 둠**: 버그를 재현하는 테스트는 고치기 전까지 실패한다. a에 넣으면 a의 PR이 CI에 막히거나, main에 빨간 테스트가 남는다. b에서 "실패 확인 → 수정 → 통과"를 한 PR 안에서 끝낸다.

## 사이클 사이에 넘기는 것

- a → b: 통합 테스트 틀(`@IntegrationTest`), 로그인 흉내 도우미, 테스트를 돌리는 CI
- b → c: Spring Security 설정 뼈대. b에서 로그인 흉내 도우미를 Security 방식으로 교체한다.
- c-1 → c-2: `User.email` 칸(인증 없이 저장됨. 인증 전에는 중복 허용, **인증된 이메일만 유일**). c-2에서 **이메일 소유 확인(인증 메일)**을 붙인 뒤에야 비밀번호 찾기에 연결한다.
- c-1 → c-3 이후: 비밀번호 변경·탈퇴 때 **다른 기기의 세션이 유지되는 한계**. 모든 세션을 끊는 방식(`SessionRegistry` 또는 DB 세션)은 인증 구조를 정할 때 다시 판단한다(**v2 백로그**). (탈퇴 후 남은 세션으로 주인 없는 글이 생길 수 있다.)
- c-2 → d: 토큰 원자적 소비(조건부 UPDATE)는 **d-2**. `email_token.user_id` 인덱스는 **d-1의 FK가 자동으로 만든다.** IP별 요청 제한(가입·마이페이지 포함), 재시도하는 영속 메일 큐, 재설정 후 다른 기기 세션 종료(`SessionRegistry`)는 **v2 백로그**.
- c-3 → d: 이번에 손으로 실행한 DB 변경 SQL을 Flyway의 첫 기록으로 옮긴다(**d-1**). 비밀번호 로그인 시도 제한은 **d-2**.
- c-3 → v2-1: 인증 구조(세션/토큰, Next.js 분리)를 정할 때 다시 손볼 부분은 [c-3 설계 8장](c3-google-login-brainstorming.md).
- c → d: `GET /articles`가 팝업을 소진하는 문제의 정책 결정은 **d-2**(UI 개편 전에 정한다). DB 외래 키(`ON DELETE CASCADE`)로 단어·글을 지우도록 테이블을 바꾸는 일은 **d-1**.

## 브리프에서 바뀐 점

- 브리프 3장 "v2-0 기반"의 1~4번을 a~d 사이클로 나눴다.
- 브리프 5-2장 완료 기준 "IDOR 재현 테스트가 존재한다"는 b로 옮겼다(위 이유).
- Java 17 → 25로 올린다(a에서 처리).
