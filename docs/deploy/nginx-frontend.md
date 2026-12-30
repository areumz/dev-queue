# 프론트 배포 (nginx)

Next 정적 파일(`frontend/out`)과 Spring을 한 주소 아래에 둔다. 이유는 [ADR 0006](../decisions/0006-session-cookie-same-origin.md), 프론트 결정은 [ADR 0007](../decisions/0007-nextjs-static-frontend.md).

## 서버 환경 (2026-12-30 확인)

- Amazon Linux 2023, nginx 1.30.4. 80과 443은 nginx만 받는다.
- Spring은 `java -jar devqueue-0.0.1-SNAPSHOT.jar`로 8080에서 돈다. nginx가 `127.0.0.1:8080`으로 전달한다.
- nginx 설정은 `/etc/nginx/conf.d/devqueue.conf` 한 파일이다. HTTPS 인증서는 Certbot(Let's Encrypt)이 관리한다(`# managed by Certbot` 줄은 고치지 않는다).
- 화면 파일은 `/var/www/devqueue/out`에 둔다.

## 라우팅

| 경로 | 보내는 곳 |
|---|---|
| `/api/` | Spring |
| `/oauth2/` | Spring (Google 로그인 시작) |
| `/login/oauth2/` | Spring (Google 돌아오는 주소) |
| `/oauth/link` | Spring (Thymeleaf 연결 확인 화면, 아래 참고) |
| `/privacy` | Spring (공개 개인정보처리방침 화면) |
| `/css/` | Spring (`/oauth/link` 화면이 쓰는 `/css/style.css`) |
| 나머지 전부 | `/var/www/devqueue/out` (정적 파일) |

## 적용한 설정

`/etc/nginx/conf.d/devqueue.conf` 전체다. 전환 전에는 443 서버 블록에 `location / { proxy_pass ... }`만 있었고, 그 자리를 `root`, 정규식 `location`, `location /`, `error_page`로 바꿨다. `listen 443`부터 아래 Certbot 줄과 80번 블록은 그대로다.

```nginx
server {
    server_name devqueue.duckdns.org;

    root /var/www/devqueue/out;

    # Spring이 맡는 경로
    location ~ ^/(api/|oauth2/|login/oauth2/|oauth/link|css/|privacy$) {
        proxy_pass http://127.0.0.1:8080;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
    }

    # 나머지는 정적 파일
    location / {
        try_files $uri $uri/index.html =404;
    }

    error_page 404 /404.html;

    listen 443 ssl; # managed by Certbot
    ssl_certificate /etc/letsencrypt/live/devqueue.duckdns.org/fullchain.pem; # managed by Certbot
    ssl_certificate_key /etc/letsencrypt/live/devqueue.duckdns.org/privkey.pem; # managed by Certbot
    include /etc/letsencrypt/options-ssl-nginx.conf; # managed by Certbot
    ssl_dhparam /etc/letsencrypt/ssl-dhparams.pem; # managed by Certbot
}
server {
    if ($host = devqueue.duckdns.org) {
        return 301 https://$host$request_uri;
    } # managed by Certbot

    listen 80;
    server_name devqueue.duckdns.org;
    return 404; # managed by Certbot
}
```

- `proxy_set_header` 네 줄은 전환 전부터 있던 것이다. Spring이 손님의 원래 주소·IP·`https` 여부를 알게 해서, Google 로그인의 `redirect_uri`가 `https://`로 맞게 만들어진다.
- 서버에 `proxy_params` 파일이 없어서 헤더를 `location` 안에 직접 적었다.
- `POST /login`은 정적 파일에 닿고 프론트가 쓰지 않는다. 로그인은 `POST /api/login`만 쓴다.
- 정규식 `location`은 `location /`보다 먼저 맞는다. Spring으로 보낼 경로를 늘리려면 정규식의 `(...)` 안에 `|`로 붙인다.

## Google 로그인 뒤 이동

Spring은 Google 로그인 뒤 다음 주소로 보낸다.

- `/login?google=…` (로그인 실패 안내): Next 로그인 화면이 받는다.
- `/mypage?google=…` (연결 결과): Next 마이페이지가 받는다.
- `/oauth/link`: 이메일로 가입한 계정과 같은 이메일의 Google로 로그인할 때 나오는 Thymeleaf 확인 화면이다. 이번 사이클에서 Next로 옮기지 않았으므로 Spring이 계속 받는다.

`/oauth/link` 화면이 보내는 주소(`redirect:/login`, `redirect:/articles`)는 전환 뒤 어긋난다. `/articles`는 Next의 `/articles/` 화면이 받아 `/home/`으로 보내 준다(Google 로그인 성공 뒤 이동도 같다). `/login`은 Next 로그인 화면으로 가서 로그인되지 않은 상태로 보인다. 드문 경로라 이번에는 두고, 백로그(`docs/v2/backlog.md`의 Google 로그인 연결 항목)에 이 화면을 없애는 일을 올려 두었다. 다음 백엔드 수정 때 화면을 없애고 위 nginx 예외도 뺀다.

## 확인한 것

2026-12-30 전환 직후 서버에서 확인했다.

| 확인 | 결과 |
|---|---|
| `curl -sI https://devqueue.duckdns.org/login` | 200. nginx가 파일을 준다 |
| `curl -sI 'https://devqueue.duckdns.org/verify-email?token=x'` | 200. 끝에 `/`가 없고 쿼리가 있어도 화면이 나온다(메일 링크 형태) |
| `curl -sI 'https://devqueue.duckdns.org/reset-password?token=x'` | 200. 비밀번호 재설정 메일 링크 형태도 열린다 |
| `curl https://devqueue.duckdns.org/api/stats/home` | 401. Spring이 응답한다 |
| 브라우저에서 화면 이동·로그인 | 정상 |

`trailingSlash: true`라서 export에는 `login/index.html`이 있고 `login.html`은 없다. `/login`은 `try_files $uri/index.html`로 바로 나가서(200, 리다이렉트 없음) 쿼리가 그대로 Next에 전달된다. 쿼리가 사라지는 경우가 보이면 아래처럼 고친다.

```nginx
location = /login   { try_files /login/index.html =404; }
location = /mypage  { try_files /mypage/index.html =404; }
```

리다이렉트가 꼭 필요하면 `return 301 $uri/$is_args$args;`로 쿼리를 직접 붙인다.

## 전환 순서 (실제로 한 순서)

1. 내 컴퓨터에서 `cd frontend && npm install && npm run build`로 `frontend/out`을 만든다.
2. `COPYFILE_DISABLE=1 tar -czf devqueue-out.tar.gz -C out .`로 묶는다.
3. `scp -i <키 파일> devqueue-out.tar.gz ec2-user@<서버 주소>:~/`로 올린다. 올리기만 하면 운영에 영향이 없다.
4. 서버에서 푼다.

   ```bash
   sudo mkdir -p /var/www/devqueue/out
   sudo tar -xzf ~/devqueue-out.tar.gz -C /var/www/devqueue/out
   sudo chmod -R a+rX /var/www/devqueue
   ```

5. 설정을 백업한다: `sudo cp /etc/nginx/conf.d/devqueue.conf ~/devqueue.conf.bak`
6. 설정을 바꾼다. **`vi`에 붙여 넣지 말고** 위 "적용한 설정" 전체를 `sudo tee /etc/nginx/conf.d/devqueue.conf > /dev/null <<'EOF' ... EOF`로 통째로 쓴다. `vi`는 입력 모드가 아닐 때 붙여 넣으면 글자가 명령으로 실행돼서 파일이 꼬인다.
7. `sudo nginx -t`로 검사한다. `syntax is ok`, `test is successful`이 나와야 한다.
8. `sudo systemctl reload nginx`로 적용한다. **이 순간부터 새 화면이 나간다.**
9. 위 `curl` 확인과 브라우저 확인(가입, 로그인, 콘텐츠 저장·수정, 단어 추가, Google 로그인, 로그아웃)을 한다. 시크릿 창으로 하면 옛 화면 캐시를 피한다.
10. Thymeleaf 화면과 컨트롤러 정리는 별도 사이클에서 한다(`/oauth/link` 예외도 그때 뺀다).

## 되돌리기

```bash
sudo cp ~/devqueue.conf.bak /etc/nginx/conf.d/devqueue.conf
sudo systemctl reload nginx
```

Spring은 계속 떠 있으므로 위 두 줄이면 옛 화면으로 돌아간다. 새 화면 파일만 바꿀 때(코드 수정 뒤 재배포)는 3~4번만 다시 하고 reload는 필요 없다.

## 확인이 필요한 것

- AWS 보안 그룹에서 8080이 외부에 열려 있지 않은지. 열려 있으면 nginx를 거치지 않고 Spring에 닿는 길이 생긴다.
