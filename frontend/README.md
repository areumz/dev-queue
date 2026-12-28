# DevQueue 프론트엔드

Next.js 정적 export(`output: 'export'`) + Tailwind v4. 서버 기능은 쓰지 않고 `/api`를 클라이언트에서 부른다.

## 실행

- 개발: `npm run dev` (Spring을 `localhost:8080`에 띄워 두면 `/api`가 그쪽으로 넘어간다)
- 검사: `npm run check` (eslint, tsc, vitest, next build 순서. 통과하면 `out/index.html`이 생긴다)
- 테스트만: `npx vitest run`

Node 22 이상. 색은 `src/styles/tokens.css`의 변수로만 쓴다.
