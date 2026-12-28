# 프론트 배포 (nginx)

Next 정적 파일(`frontend/out`)과 Spring을 한 주소 아래에 둔다. 이유는 [ADR 0006](../decisions/0006-session-cookie-same-origin.md), 프론트 결정은 [ADR 0007](../decisions/0007-nextjs-static-frontend.md).

## 라우팅

| 경로 | 보내는 곳 |
|---|---|
| `/api/` | Spring |
| `/oauth2/` | Spring (Google 로그인 시작) |
| `/login/oauth2/` | Spring (Google 돌아오는 주소) |
| `/oauth/link` | Spring (Thymeleaf 연결 확인 화면, 아래 참고) |
| `/privacy` | Spring (공개 개인정보처리방침 화면) |
| `/css/` | Spring (`/oauth/link` 화면이 쓰는 `/css/style.css`) |
| 나머지 전부 | `frontend/out` |

## 예시 설정

`root`는 서버에 복사해 둔 `out/` 위치로 바꾼다.

```nginx
server {
    listen 80;
    server_name devqueue.duckdns.org;

    root /var/www/devqueue/out;

    location /api/          { proxy_pass http://127.0.0.1:8080; include /etc/nginx/proxy_params; }
    location /oauth2/       { proxy_pass http://127.0.0.1:8080; include /etc/nginx/proxy_params; }
    location /login/oauth2/ { proxy_pass http://127.0.0.1:8080; include /etc/nginx/proxy_params; }
    location /oauth/link    { proxy_pass http://127.0.0.1:8080; include /etc/nginx/proxy_params; }
    location = /privacy     { proxy_pass http://127.0.0.1:8080; include /etc/nginx/proxy_params; }
    location /css/          { proxy_pass http://127.0.0.1:8080; include /etc/nginx/proxy_params; }

    location / {
        try_files $uri $uri/index.html =404;
    }

    error_page 404 /404.html;
}
```

`proxy_params`에는 `Host`, `X-Forwarded-For`, `X-Forwarded-Proto`를 넣는다. 서버에 그 파일이 없으면 `proxy_set_header`로 직접 적는다.

Google이 돌려보내는 주소(`redirect_uri`)가 맞으려면 HTTPS로 서비스하고 `X-Forwarded-Proto`, `Host`를 Spring에 넘겨야 한다(배포 때 확인).

`POST /login`은 정적 파일에 닿고 프론트가 쓰지 않는다. 로그인은 `POST /api/login`만 쓴다.

## Google 로그인 뒤 이동

Spring은 Google 로그인 뒤 다음 주소로 보낸다.

- `/login?google=…` (로그인 실패 안내): Next 로그인 화면이 받는다.
- `/mypage?google=…` (연결 결과): Next 마이페이지가 받는다.
- `/oauth/link`: 이메일로 가입한 계정과 같은 이메일의 Google로 로그인할 때 나오는 Thymeleaf 확인 화면이다. 이번 사이클에서 Next로 옮기지 않았으므로 Spring이 계속 받는다.

`/oauth/link` 화면이 보내는 주소(`redirect:/login`, `redirect:/articles`)는 전환 뒤 어긋난다. `/articles`는 Next의 `/articles/` 화면이 받아 `/home/`으로 보내 준다(Google 로그인 성공 뒤 이동도 같다). `/login`은 Next 로그인 화면으로 가서 로그인되지 않은 상태로 보인다. 드문 경로라 이번에는 두고, 백로그(`docs/v2/backlog.md`의 Google 로그인 연결 항목)에 이 화면을 없애는 일을 올려 두었다. 다음 백엔드 수정 때 화면을 없애고 위 nginx 예외도 뺀다.

## 확인할 것 (배포 때 확인)

`trailingSlash: true`라서 export에는 `login/index.html`이 있고 `login.html`은 없다. `/login?google=x`는 `try_files $uri/index.html`로 바로 내보내거나, nginx가 `/login`을 `/login/`으로 돌려보내는 디렉터리 리다이렉트를 거친다. 둘 중 어느 쪽이든 쿼리(`?google=…`)가 살아 있어야 Next가 안내 문구를 띄운다. 아직 시험하지 않았다. 배포 때 다음을 확인한다.

```bash
curl -I 'http://devqueue.duckdns.org/mypage?google=linked'
curl -I 'http://devqueue.duckdns.org/login?google=LINK_REQUIRED'
```

- 200이면 통과. `index.html`을 바로 내보낸 것이다.
- 301/302면 `Location`에 `?google=linked`가 그대로 있어야 한다.
- `Location`에서 쿼리가 빠지면 아래처럼 명시적으로 고친다.

```nginx
location = /login        { try_files /login/index.html =404; }
location = /mypage       { try_files /mypage/index.html =404; }
```

`try_files`는 내부 처리라 원래 쿼리가 그대로 Next에 전달된다(브라우저 주소도 `/login?google=x` 그대로). 리다이렉트가 꼭 필요하면 `return 301 $uri/$is_args$args;`로 쿼리를 직접 붙인다.

같이 확인한다.

- Spring의 옛 Thymeleaf `/login` GET에 더 이상 닿지 않는다. `/login`은 위 규칙으로 항상 Next `login/index.html`이 받는다.
- 쿠키는 같은 주소라서 세션·CSRF가 그대로 동작한다. 로그인 뒤 `GET /api/csrf`가 200을 주고 쓰기 요청이 통과하는지 본다.
- 없는 주소가 `404.html`을 보여 주는지 본다.
- 메일 링크는 끝에 `/`가 없다(`MailLinks.java`). 쿼리가 살아 있는지 본다.

```bash
curl -I 'http://devqueue.duckdns.org/verify-email?token=x'
curl -I 'http://devqueue.duckdns.org/reset-password?token=x'
```

- Google 로그인 성공 뒤 `/articles`가 `/home/`으로 가는지 본다.

## 전환 순서

1. `cd frontend && npm install && npm run build`로 `frontend/out`을 만든다.
2. `out/` 안을 서버의 `root` 위치로 복사한다.
3. 위 nginx 규칙을 넣고 `nginx -t`로 검사한 뒤 reload한다.
4. 스모크 테스트: 가입, 로그인, 콘텐츠 저장, 단어 추가, Google 로그인, 로그아웃. 위 `curl` 확인 포함.
5. 문제가 있으면 nginx 설정을 되돌리면 된다. Spring은 그대로 떠 있다.
6. Thymeleaf 화면과 컨트롤러 정리는 별도 사이클에서 한다(`/oauth/link` 예외도 그때 뺀다).
