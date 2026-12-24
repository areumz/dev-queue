# v2-1a-3 새 UI용 데이터 API 설계

> 상위 문서: [v2-1 개요](README.md)<br />
> 앞 단계: [a-1 API 핵심](a1-api-core-brainstorming.md), [a-2 계정 API](a2-account-api-brainstorming.md)<br />
> 목표: 새 디자인 화면(내 큐·글 상세·단어장·팝업·홈)이 쓸 **데이터를 API에 채운다.** Thymeleaf 화면은 그대로 동작한다.

---

## 0. 이번 단계의 목적

- Next.js(b)가 화면을 만들 때 데이터가 모자라 API를 다시 고치지 않게 한다.
- 새 기능은 없다. 읽기 상태 3단계, 저장 시각, 단어 예문, 전체 단어 목록, 홈 통계를 **지금 데이터 위에** 얹는다.
- a-1·a-2 규칙(401·에러 JSON·CSRF·남의 리소스 404, 응답에 `userId` 없음)을 그대로 따른다.

---

## 1. 범위

**넣는 것**

1. 읽기 상태 3단계(대기·진행 중·완료)와 상태 변경 API
2. 글·단어의 저장 시각, 글의 완료 시각
3. 단어의 예문(`contextSentence`)
4. 전체 단어 목록 API(암기 여부·검색·정렬)
5. 단어 수정 API(단어·뜻·예문)
6. 홈 통계 API(저장·완료·새 단어 수, 30일 활동, 연속 일수)

**넣지 않는 것**

- "오늘의 큐 3개"와 진행률. 대기, 진행중, 완료 상태가 이미 있으므로 해당 기능은 시안에서 우선 제외한다.
- 서버가 주소를 열어 제목을 채우는 기능(SSRF 방어가 필요). 지금 필요한 건 직접 입력과 **확장 프로그램이 탭 제목을 읽어 보내는 것**뿐이다. 백로그에 올린다.
- 글 없이 단어 추가 기능은 별도로 두지 않는다. 단어는 항상 글에 붙는다. 글이 중심이고 단어는 서브다.
- 페이지 나누기, 상태 필터, 영상/문서 구분(프론트가 주소로 계산), 리포트·Top 5.
- `lookup` 응답 확장(저장 시각·상태). c에서 한다. 데이터는 이번에 생긴다.
- Thymeleaf 화면 변경.

---

## 2. 결정 사항

| 항목 | 결정 | 이유 |
| --- | --- | --- |
| 읽기 상태 | `WAITING`·`IN_PROGRESS`·`DONE`. **사용자가 직접 고른다.** 열람으로 자동 변경하지 않는다 | 읽는 중을 체크하고 싶은 사람만 쓰는 부가 기능. 조회(GET)가 데이터를 바꾸지 않는다. |
| 기존 읽음 값 | `is_read=true`는 `DONE`, 아니면 `WAITING`으로 옮긴다 | |
| 상태 변경 경로 | 새 `PUT /api/articles/{id}/status`와 옛 Thymeleaf 읽음 토글이 **같은 서비스 메서드 하나**(`ArticleService.changeStatus`)를 쓴다. 상태 대입, `completed_at` 기록·비우기, 이벤트 기록이 모두 이 메서드 안에만 있다 | 길이 둘인데 규칙이 한쪽에만 걸리면 Thymeleaf에서 완료한 글이 홈 통계에서 빠진다. |
| 저장 시각 | 글·단어에 `created_at`. **옛 데이터는 비운다(null).** 다만 글은 `user_event`의 `ARTICLE_SAVED`가 있으면 그 시각을 복사한다 | 마이그레이션 시각으로 채우면 옛 글이 전부 "방금 저장"이 되는 거짓 정보다. |
| 정렬 | "최근 저장 순"은 `id` 내림차순 | id는 저장 순서대로 커진다. 시각이 비어 있어도 정확하다. |
| 완료 시각 | 글에 `completed_at`. 완료로 바꿀 때 기록하고, 다른 상태로 돌리면 비운다. 옛 완료 글은 `user_event`의 마지막 `ARTICLE_MARKED_READ` 시각이 있으면 복사하고 없으면 null | 통계가 같은 날 되돌렸다 다시 완료한 글을 두 번 세지 않는다. |
| 예문 | 단어에 `context_sentence` 선택 입력, 최대 500자(브리프). 빈 문자열은 null로 저장 | 단어 / 뜻 / 예문 3칸으로 간다. 뜻 칸 이름은 그대로 `meaning`이다. |
| 전체 단어 목록 | `GET /api/vocabularies`. 쿼리는 서버에서 처리하고 페이지 나누기는 없다 | 한 사람의 단어는 수백 개 수준이다. |
| 홈 통계 | **글·단어의 시각 컬럼으로 센다.** `user_event`를 집계하지 않는다 | 되돌려도 중복되지 않아 정확하다. `user_event`는 추천용으로 계속 남긴다. |
| 시각 저장 기준 | 새 컬럼은 `user_event`와 같게 **`Asia/Seoul` 벽시계 시각**(`LocalDateTime.now(clock)`)으로 저장한다. 확인 결과 `user_event.created_at`도 같은 방식(`UserEventRecorder`)으로 저장되고, DB 연결에 시간대 설정이 없다(`DATETIME`은 시간대 변환이 없다). 그래서 백필은 값을 **그대로 복사하고 변환하지 않는다** | 둘 다 Seoul이므로 어긋남이 없다. 이 전제가 깨지면(누군가 시간대 설정을 추가하면) 테스트가 잡도록 고정한다(6장). |
| 날짜 기준 | `Asia/Seoul`(기존 `Clock`). 날짜 집계는 DB의 `DATE()`·`NOW()`·`CURDATE()`에 맡기지 않고, **서비스가 내 글·단어를 읽어 자바에서 Seoul 날짜(`LocalDateTime.toLocalDate()`)로 묶는다**(DB 날짜 범위 쿼리는 나중의 개선 경로) | DB 서버의 시간대에 결과가 흔들리지 않는다. 하루 경계가 사용자 기대와 같다. |
| DB | Flyway 새 번호(V9부터). 만든 `V*.sql`은 고치지 않는다 | V7은 Java 마이그레이션이라 번호가 비어 있지 않다. |

---

## 3. 접근 비교 (홈 통계)

| | 방식 | 장점 | 단점 |
| --- | --- | --- | --- |
| 1 | `user_event` 집계 | 컬럼 추가가 적다 | 완료→대기→완료인 글이 있을 경우 두 번 세야한다. 상태 이벤트를 따로 정리해야 한다 |
| **2 (선택)** | 시각 컬럼 집계 | 정확하다. `created_at`은 "n일 전 저장"에도 필요하다 | `completed_at` 컬럼이 하나 더 생긴다 |

두 방식 모두 옛 완료 글의 과거 잔디는 비어 있다.

---

## 4. DB 변경 (마이그레이션)

**article**

| 칸 | 정의 | 옛 데이터에 넣을 값 |
| --- | --- | --- |
| `status` | `VARCHAR(20) NOT NULL DEFAULT 'WAITING'` | `is_read`가 참이면 `DONE` |
| `created_at` | `DATETIME(6) NULL` | `user_event`의 `ARTICLE_SAVED` 중 가장 이른 시각 |
| `completed_at` | `DATETIME(6) NULL` | 상태가 `DONE`인 글만, 마지막 `ARTICLE_MARKED_READ` 시각 |

- `is_read` 칸은 **지우지 않는다.** 엔티티가 더는 쓰지 않고, 옛 앱으로 되돌려도 INSERT가 실패하지 않는다. 지우는 건 안정된 뒤 새 마이그레이션이다(백로그).

**vocabulary**

| 칸 | 정의 | 옛 데이터에 넣을 값 |
| --- | --- | --- |
| `context_sentence` | `VARCHAR(500) NULL` | 비워 둔다 |
| `created_at` | `DATETIME(6) NULL` | 비워 둔다(이벤트가 단어 id를 갖지 않아 복사할 수 없다) |

### 엔티티·서비스 변경

- `Article.isRead()`는 `status == DONE`을 돌려주는 계산 메서드로 남긴다. Thymeleaf 템플릿(`article.read`)은 고치지 않는다.
- **상태를 바꾸는 코드는 한 곳이다.** `ArticleService.changeStatus(id, userId, status)`가 소유권 확인, 같은 상태면 아무것도 안 함, 상태 대입, `completed_at`(`DONE`이 되면 `now(clock)`, `DONE`을 벗어나면 null), 이벤트 기록을 모두 한다. 새 PUT API와 옛 읽음 토글이 둘 다 이 메서드를 부른다. 지금 `toggleRead`는 이 메서드를 부르는 얇은 껍데기가 되고(`DONE`이면 `WAITING`, 아니면 `DONE`), 엔티티의 `toggleRead()`는 지운다. 이를 위해 `ArticleService`가 `Clock`을 받는다.
- **시간대**: 새 컬럼은 `Asia/Seoul` 시각으로 저장한다. `user_event.created_at`도 같은 방식이라 백필은 `UPDATE`와 상관 서브쿼리로 값만 복사한다(변환 없음). 엔티티·서비스는 `LocalDateTime.now(clock)`만 쓰고, 마이그레이션 SQL에서도 `NOW()`를 쓰지 않는다.

**빌더가 정할 것**: 마이그레이션을 한 파일로 할지 나눌지, 엔티티가 시각을 받는 방식(`Clock`을 서비스에서 넘긴다. 엔티티가 `now()`를 직접 부르지 않는다), `ddl-auto=validate`에 맞는 컬럼 타입 매핑(`UserEvent.eventType`처럼 `@JdbcTypeCode(VARCHAR)`).

---

## 5. API

모두 `/api` 아래. POST·PUT은 CSRF 헤더 필요. 남의 리소스는 404.

**글**

| 메서드·경로 | 변화 |
| --- | --- |
| `GET /api/articles`, `GET /api/articles/{id}` | 응답의 `read`(boolean)를 **`status`로 바꾸고** `createdAt`(시간대 표시 없는 서울 시각 문자열 `2026-12-24T10:15:30`, 소수 초가 붙을 수 있다 예: `2026-12-24T10:15:30.123456`, null 가능)을 더한다. 다른 시각 필드도 같은 형식이다. 목록은 **최근 저장 순**(id 내림차순)이다. 아직 b가 없어 쓰는 클라이언트가 없다 |
| `PUT /api/articles/{id}/status` | `{status}` → `204`. 값이 목록에 없으면 `400 INVALID_REQUEST`. 같은 상태로 보내면 아무 일도 하지 않는다(이벤트도 남기지 않는다) |

상태 변경은 사용자 이벤트로 기록한다: `DONE`은 `ARTICLE_MARKED_READ`, `WAITING`은 `ARTICLE_MARKED_UNREAD`, `IN_PROGRESS`는 새 `ARTICLE_MARKED_IN_PROGRESS`. 단어를 고치면 `WORD_EDITED`(새 종류, 글 id 포함)를 남긴다. `event_type` 칸이 문자열이라 DB 변경은 없다.

**단어**

| 메서드·경로 | 변화 |
| --- | --- |
| `POST /api/articles/{id}/vocabularies` | 요청에 `contextSentence?`를 더한다(최대 500자, 넘으면 400) |
| `PUT /api/vocabularies/{id}` | **새로 만든다.** `{word, meaning, contextSentence?}` → `204`. 글 수정(`PUT /api/articles/{id}`)처럼 통째로 바꾼다: 예문을 생략하거나 빈 문자열로 보내면 예문이 지워진다. 검증은 추가와 같다(단어·뜻 필수 255자, 예문 500자). 남의 단어는 `404`. 암기 여부·글·저장 시각은 바뀌지 않는다 |
| `GET /api/articles/{id}/vocabularies` | 응답에 `contextSentence`, `createdAt`을 더한다 |
| `GET /api/popup` | 각 단어에 `contextSentence`를 더한다 |
| `GET /api/vocabularies?memorized=&q=&sort=` | **새로 만든다.** 내 모든 단어. `memorized`는 `true`·`false`(생략하면 전체), `q`는 단어·뜻에 포함된 글자 검색(대소문자 무시, `%`·`_`는 글자 그대로), `sort`는 `NEWEST`(기본, id 내림차순)·`OLDEST`·`ALPHA`(단어 철자순, 대소문자 무시). 값은 대문자로 쓴다(`category=AI`처럼). 항목: `{id, word, meaning, contextSentence, memorized, createdAt, articleId, articleTitle}` |

단어에는 `user_id`가 없으므로 소유권은 글을 거쳐 확인한다(지금과 같다).

**홈 통계**

`GET /api/stats/home` →

```json
{
  "totals": { "articles": 40, "done": 12, "words": 85 },
  "streakDays": 12,
  "days": [ { "date": "2026-12-24", "saved": 2, "done": 1, "newWords": 3 } ]
}
```

- `days`는 오늘까지 30일, 날짜 오름차순, 활동이 없는 날도 0으로 채워서 준다. 7일 막대는 프론트가 마지막 7개를 쓴다.
- `saved`는 그날 `created_at`인 글, `done`은 그날 `completed_at`인 글(현재 완료 상태인 것), `newWords`는 그날 `created_at`인 단어 수다.
- `streakDays`는 `saved`·`done`·`newWords` 중 하나라도 있는 날이 이어진 일수다. **오늘 아직 활동이 없으면 어제까지의 연속을 센다**(아침에 0으로 보이지 않게, 내 판단). 계산은 최근 366일까지만 본다.
- 날짜 구분은 Seoul 기준이다. 서비스가 내 글·단어를 읽어 `LocalDate.now(clock)` 기준 30일(연속 일수는 366일) 안의 값을 `LocalDateTime.toLocalDate()`로 자바에서 묶는다(DB 날짜 범위 쿼리는 나중의 개선 경로). SQL의 `DATE()`·`NOW()`는 쓰지 않는다.
- 읽기 전용이라 이벤트를 기록하지 않는다.

---

## 6. 테스트·규칙

- `/api` 테스트는 `@IntegrationTest @Transactional`, `loginAs`, 쓰기에 `.with(csrf())`. 응답에 `userId`가 없음을 확인한다.
- 남의 글 상태 변경은 404, 남의 단어는 목록에 안 나오고 수정도 404다.
- 단어 수정: 예문 지우기(생략·빈 문자열), 길이 초과 400, 암기 여부 유지, 단어 이벤트 기록.
- 마이그레이션 백필은 a-1처럼 임시 스키마 테스트로 확인한다(`is_read`→`status`, 이벤트→시각).
- 통계는 `Clock`을 고정해 날짜 경계(자정 전후), 빈 날, 완료 후 되돌리기, 연속 일수(오늘 활동 유무)를 확인한다.
- **경로 일원화**: Thymeleaf 읽음 토글(`POST /articles/{id}/read`)로 완료해도 `completed_at`이 채워지고 홈 통계의 `done`에 잡힌다. 토글로 되돌리면 `completed_at`이 비고 통계에서 빠진다. 이벤트도 새 API와 같은 종류로 남는다.
- **시간대**: 백필한 `created_at`·`completed_at`의 **날짜**가 원본 `user_event` 시각의 Seoul 기준 날짜와 같다(자정 직전·직후 이벤트 각각). 새 컬럼과 `user_event`가 같은 방식으로 저장되는지(같은 `Clock`으로 저장한 글의 `created_at`과 `ARTICLE_SAVED` 이벤트 시각이 같은 날짜) 확인하는 테스트를 둔다.
- Thymeleaf 화면의 읽음 토글과 기존 테스트가 그대로 통과해야 한다.

---

## 7. 배포 주의와 알려진 한계

- 시작할 때 Flyway가 V9~를 적용한다. 배포 전에 RDS 스냅샷을 찍는다(a-1과 같다).
- 옛 앱으로 되돌리면 새 앱에서 바꾼 읽기 상태는 옛 앱에 보이지 않는다(옛 앱은 `is_read`만 읽는다). 컬럼은 모두 NULL 허용이거나 기본값이 있어 옛 앱의 저장은 깨지지 않는다.
- **`ARTICLE_MARKED_IN_PROGRESS`는 옛 앱에서 문제없다.** 확인 결과 앱은 `user_event`를 쓰기만 하고(`UserEventRecorder`) 읽는 코드가 없다(`findByUserIdOrderByIdAsc`는 테스트에서만 쓴다). 모르는 이벤트 값을 만나도 읽지 않으니 예외가 나지 않는다. 다만 앞으로 이벤트를 읽는 코드(추천·분석, v2-2)는 모르는 값을 건너뛰게 만든다.
- 옛 글·옛 단어는 저장 시각이 없을 수 있다. 옛 완료 글은 완료 시각이 없을 수 있다. 과거 잔디는 d-1 이전이 비어 있다.
- 완료를 취소하면 그 글은 완료 통계에서 빠진다(현재 상태 기준).
- V11 이후 새 글은 `is_read = 0`이라 옛 앱도 읽을 수 있다(배포 뒤 만든 글의 읽기 상태는 옛 앱에 동기화되지 않을 뿐이다).
- `is_read` 칸이 남는다(백로그).

---

## 8. 이어지는 사이클에 넘기는 것

- a-3 → b: `status`·`createdAt`·`contextSentence`가 응답에 있다. 시안의 "오늘의 큐 3개" 칸과 링크 붙여넣기 자동 채우기는 만들지 않는다. 단어 입력 칸은 단어 / 뜻 / 예문이다.
- a-3 → c: 확장은 탭 제목·주소를 읽어 `POST /api/articles`로 보낸다. `lookup` 응답의 저장 시각·상태는 c에서 더한다. 예문은 `contextSentence`로 받는다. LLM 뜻 생성은 c.
