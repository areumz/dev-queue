# 0007. Next.js 정적 export 프론트를 frontend/에 둔다

- 상태: 확정 (2026-12-27)
- 사이클: v2-1b

## 맥락

Thymeleaf 화면을 대신할 프론트를 만든다. 서버 기능에 의존하지 않고, 배포는 [0006](0006-session-cookie-same-origin.md)대로 nginx 한 주소 아래에 둔다.

## 선택지

- **A. Next.js `output: 'export'`**: 빌드 때 HTML을 완성해 정적 파일로 낸다.
- **B. Vite + React SPA**: 가볍지만 HTML이 빈 `<div id="root">`로 시작한다.

## 결정

A. 코드는 저장소 루트의 `frontend/`에 둔다.

- 콘텐츠 상세는 동적 경로 대신 `/article/?id={id}`로 한다. 정적 export는 빌드 때 모든 `[id]` 값을 알아야 하는데 콘텐츠 id는 사용자가 만들 때마다 생긴다. 쿼리로 받으면 HTML 한 장으로 모든 id를 처리한다.
- 스타일은 Tailwind v4를 쓰고, 색·간격은 `src/styles/tokens.css`의 CSS 변수로만 정한다. Tailwind가 그 변수를 가져다 쓴다.
- `trailingSlash: true`. 화면마다 `login/index.html`처럼 폴더 안 `index.html`이 생겨 nginx `try_files`로 그대로 내보낼 수 있다.
- `next dev`에서만 `rewrites`로 `/api`, `/oauth2`, `/login/oauth2`를 `http://localhost:8080`에 넘긴다. export 빌드에는 넣지 않는다.
- 쿠키·CSRF는 0006대로 같은 주소의 세션 쿠키를 쓴다. 프론트는 `GET /api/csrf`로 토큰을 받아 `X-CSRF-TOKEN`에 실어 보낸다.
- 테스트는 Vitest + React Testing Library.
- 상태 관리 라이브러리(Redux, Zustand, TanStack Query 등)는 쓰지 않는다. 여러 화면이 함께 읽는 값은 로그인 사용자(`lib/session.tsx`)와 토스트(`components/Toast.tsx`) 둘뿐이라 React 기본 Context로 충분하다. 나머지는 각 화면의 `useState`로 둔다. 정적 export라 데이터를 모두 브라우저에서 받으므로, 로딩·오류·다시 시도·낡은 응답 무시를 화면마다 직접 짠다(서버 상태 라이브러리가 해 주는 일). 같은 서버 데이터를 여러 화면이 나눠 쓰는 곳이 늘면(지금은 홈 링 새로고침, 내 큐 "실행 취소" 이벤트 정도) 서버 상태 라이브러리를 새 ADR로 정한다.

## 이유

- 랜딩 한 장의 SEO와 링크 미리보기(`og:` 태그)에는 빌드 때 완성된 HTML이 낫다. Vite SPA는 빈 root로 시작한다.
- 공개 페이지가 늘 때 Next가 더 넓히기 쉽다. 다만 아래 한계를 알고 고른 것이다.

## 결과

- 정적 export에는 SSR이 없다. 나중에 SSR이 필요한 공개 페이지가 생겨도 설정 하나로 켤 수 없다. Node 서버를 따로 두거나 빌드 때 미리 그려 두는 방식을 그때 새 ADR로 정한다.
- 서버 컴포넌트 데이터 요청, 서버 액션, route handler, middleware, `next/image` 최적화는 쓸 수 없다. 데이터는 클라이언트가 `/api`로 받는다.
- `/article/?id=`는 주소에 id가 드러나고, id가 없거나 잘못되면 화면 안에서 404를 보여 줘야 한다.
- nginx 규칙이 필요하다. 절차는 [nginx-frontend.md](../deploy/nginx-frontend.md).
- Vercel 같은 별도 호스팅은 쓰지 않는다(0006).
