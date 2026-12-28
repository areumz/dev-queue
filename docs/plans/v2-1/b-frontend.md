# v2-1 b Next.js 프론트엔드 구현 계획

설계: [b-frontend-design-brainstorming.md](../../brainstorming/v2-1/b-frontend-design-brainstorming.md)

## 목표

Thymeleaf 화면을 대신할 Next.js 정적 프론트를 `frontend/`에 만든다. 지금 있는 `/api`만으로 설계 문서의 화면이 모두 동작한다. 백엔드는 바꾸지 않는다.

## 접근

- Next.js `output: 'export'`로 정적 파일을 만들고, 배포 때 nginx가 `/api`는 Spring으로, 나머지는 정적 파일로 보낸다([ADR 0006](../../decisions/0006-session-cookie-same-origin.md)).
- 서버 통신은 `src/lib/api.ts` 한 곳을 지난다. CSRF 토큰 받기와 다시 받기, 에러 JSON, 로그인 만료(401)를 여기서 처리한다.
- Next.js를 고른 이유는 랜딩 SEO(빌드 때 HTML이 완성됨)와 공개 페이지가 늘 때의 확장성이다. 로그인 뒤 화면은 SPA처럼 동작한다(설계 4장).
- 콘텐츠 상세는 id가 늘어나는 경로를 미리 만들 수 없어서 `/article/?id=`로 한다.
- 색은 `tokens.css`의 변수로만 쓴다. Tailwind v4가 그 변수를 가져다 쓴다.
- 테스트는 Vitest와 React Testing Library. 화면마다 상태(로딩·빈·오류)와 키보드 동작을 시험한다.

## 이번에 만들지 않는 것

- 홈 아래 "둘러보기"와 맞춤 추천 설문 버튼(데이터와 설문이 생길 때까지 숨김).
- Google로 가입하는 흐름, 개인정보처리방침 페이지, 비밀번호 없는 계정의 비밀번호 설정.
- 확장 프로그램(c).

## 공통 제약

- 커밋은 승인 뒤에 한다. 설계·계획 문서는 `feature/v2-1b-frontend-design`에서 먼저 PR로 머지하고, 구현은 그 뒤 main에서 분기한 `feature/v2-1b-frontend`에서 한다.
- 모든 검사는 `cd frontend && npm run check`(eslint, tsc, vitest, next build).
- 만든 화면은 목업과 디자인 문서 9·10장의 값을 따른다.

## 주의해서 볼 곳

- 오늘의 단어 팝업: 서버는 "확인"을 받아야만 그날 팝업을 끝낸다. 새로고침해도 같은 단어가 뜨고, 확인한 뒤에는 뜨지 않아야 한다.
- 오늘 완료 수: `days`에 오늘이 없을 때와 서울 시각 자정 전후.
- 상태를 빠르게 연타하거나 요청이 실패할 때 화면이 서버 결과로 맞춰지는지.
- 로그인 뒤 이동 주소가 외부 주소면 무시하는지. 낡은 CSRF 토큰이면 한 번만 다시 시도하는지.
- 긴 제목, 없는 `?id=`, 남의 콘텐츠(404).

## Task 순서

| # | 우선순위 | 내용 |
|---|---|------|
| 1 | P0 | 프로젝트 뼈대, 색 토큰 |
| 2 | P0 | API 클라이언트와 타입 |
| 3 | P0 | 세션, 로그인 가드 |
| 4 | P0 | 폼 컴포넌트 |
| 5 | P0 | 다이얼로그, 토스트, 탭, 링 |
| 6 | P0 | 앱 껍데기와 404(404는 설계상 P2지만 상세 화면이 쓰므로 앞당김) |
| 7 | P0 | 로그인, 가입 |
| 8 | P0 | 이메일 인증, 비밀번호 찾기·재설정 |
| 9 | P1 | 내 큐 |
| 10 | P1 | 링크 추가 |
| 11 | P1 | 콘텐츠 상세 |
| 12 | P1 | 단어장 |
| 13 | P1 | 오늘의 단어 팝업 |
| 14 | P1 | 홈, 콘텐츠 0개 홈 |
| 15 | P2 | 마이페이지 |
| 16 | P2 | 랜딩 |
| 17 | P2 | 점검, ADR, nginx 문서 |

Task 1~8이 기반이다. Task 13(팝업 규칙)과 Task 14(날짜 계산)가 가장 틀리기 쉽다.

## 배포 때 주의

- 프론트는 `frontend/out`만 만든다. nginx 전환은 이 계획 밖이고 Task 17의 문서가 순서를 적는다.
- Google 로그인 뒤 Spring이 `/oauth/link`로 보내는 Thymeleaf 화면은 아직 Next로 옮기지 않았다. nginx가 이 경로를 Spring으로 넘겨야 한다.

## 알려진 한계

- 목업 소스를 `docs/brainstorming/v2-1/b-mockup/`에 넣었다. `.dc.html`은 artifact 런타임이 있어야 화면으로 열린다. 파일 안의 레이아웃·문구·CSS는 그대로 읽을 수 있다.
- `Allo` 글꼴은 npm 패키지 `allo-font`(OFL-1.1)를 `frontend/`에 설치해서 쓴다. 지금은 저장소 루트에 잘못 설치돼 있다(`package.json`, `node_modules`).
- 브라우저 자동 e2e 테스트는 없다. 수동 점검표만 있다.
