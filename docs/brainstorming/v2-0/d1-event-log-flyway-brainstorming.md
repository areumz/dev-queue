# v2-0d-1 DB 변경 관리(Flyway)와 행동 기록(`user_event`) 설계

> 상위 문서: [v2-0 개요](README.md)<br />
> 앞 단계: [c-3 Google 로그인](c3-google-login-brainstorming.md)<br />
> 목표: DB 구조 변경이 **파일로 기록**되고, 삭제가 **DB 차원에서 정리**되며, 추천에 쓸 **행동 기록을 지금부터 쌓는다.**

---

## 0. 이번 단계의 목적

- 지금까지 테이블 변경은 `ddl-auto=update`와 손으로 실행한 SQL에 흩어져 있다. 어떤 구조가 맞는지 기록이 없다. → **Flyway**로 변경 이력을 파일로 남긴다.
- 테이블 사이에 FK가 없어서 고아 행이 생길 수 있다. → **FK + `ON DELETE CASCADE`**를 건다.
- 추천(v2-2, v2-4)은 행동 기록에 의존하고, **안 남긴 과거 행동은 되살릴 수 없다.** → **`user_event`**를 지금부터 쌓는다.

---

## 1. 범위

**넣는 것**

- Flyway 도입. c-3까지의 구조를 첫 기록(V1)으로
- 이미 테이블이 있는 운영 DB는 **baseline**으로 편입
- `ddl-auto`를 `validate`로, `show-sql` 정리
- FK 3개 + `ON DELETE CASCADE`: `article.user_id`, `vocabulary.article_id`, `email_token.user_id`
- `user_event` 테이블과 기록 11종
- 개인정보처리방침에 행동 기록 한 줄 추가

**넣지 않는 것**

- 팝업 노출 기록(팝업 정책이 정해진 뒤, d-2)
- `user_event`를 읽는 쪽(추천, 리포트, 통계)
- 이벤트 중복 제거, 보관 기간 정책
- `url_key` (v2-1)

**부수 효과.** MySQL(InnoDB)은 FK 칸에 인덱스가 없으면 자동으로 만든다. 그래서 `email_token.user_id` 인덱스 숙제가 이번에 같이 해결된다(`article.user_id`, `vocabulary.article_id`도 포함).

---

## 2. 결정 사항

| 항목 | 결정 | 이유 |
| --- | --- | --- |
| 변경 관리 도구 | **Flyway** (`flyway-core`, `flyway-mysql`). 파일은 `src/main/resources/db/migration` | README·c-1~c-3에서 d에 하기로 한 일. Spring Boot가 시작할 때 자동 실행한다. |
| V1 | **c-3 시점 전체 구조의 스냅샷.** 운영 `SHOW CREATE TABLE` 출력과 대조해 작성 | c-3 SQL은 운영에 이미 실행됐다. 같은 SQL을 V2로 다시 실행할 수 없다. |
| 새 DB(로컬·테스트·CI) | V1부터 순서대로 실행 | |
| 운영 DB | **baseline = 1.** V1은 건너뛰고 V2부터 실행 | 이미 있는 DB라서 |
| baseline 설정 위치 | **첫 배포 때만** 서버 `~/application.properties`에 `baseline-on-migrate=true`, `baseline-version=1`. 끝나면 제거 | 상시 켜 두면 엉뚱한 비어 있지 않은 DB도 조용히 기준선 처리된다. |
| FK 마이그레이션 | **파일 하나에 문장 하나**: V2(`article`), V3(`vocabulary`), V4(`email_token`), V5(`user_event`) | MySQL의 DDL은 롤백되지 않는다. 하나가 실패해도 앞 단계는 깨끗하게 끝난 상태로 남는다. |
| `ddl-auto` | 모든 프로필에서 **`validate`** | 엔티티와 DB 구조가 어긋나면 앱이 시작되지 않는다. 구조는 Flyway만 바꾼다. |
| 테스트 DB 구조 | `create-drop` 대신 **Flyway 실행 + `validate`** | SQL 파일이 엔티티와 맞는지 CI에서 매번 검증된다. |
| `show-sql` | 기본값 없음(끔). `.example`에서 제거 | 로그에 SQL이 남는 건 운영에 불필요하다. 로컬에서 보고 싶은 사람이 자기 파일에 켠다. |
| 기록 위치 | **서비스 메서드 안에서, 같은 트랜잭션**으로 `UserEventRecorder`가 저장 | Controller에 로직을 두지 않는다. 기록이 실패하면 작업 전체가 실패한다(조용히 누락되는 것보다 낫다. 소급 불가). |
| `article_id`에 FK | **걸지 않는다** | 글을 지워도 "저장했다가 삭제함" 기록이 남아야 한다. |
| 탈퇴 시 `user_event` | **같이 삭제**(`user_id` FK의 CASCADE) | c-1에서 "개인정보가 실제로 사라진다"고 했다. 추천 데이터가 그만큼 줄어드는 건 감수한다. |
| 고아 행 | 배포 전 조회 → 확인 → 삭제 | FK를 걸면 고아 행이 있는 DB에서 V2~V4가 실패한다. |

---

## 3. 이슈와 해결

### 이슈 1. 운영 DB는 이미 있다

Flyway를 빈 DB에만 쓰면 쉽지만, 운영에는 `ddl-auto`와 손 SQL로 만든 테이블이 있다. baseline으로 "V1 상태까지는 이미 적용됨"이라고 표시해 V2부터 실행한다. **V1이 운영 구조와 다르면 이후 변경이 어긋난다.** 그래서 배포 전에 `SHOW CREATE TABLE`로 대조하고, 시작할 때 `validate`가 한 번 더 확인한다.

### 이슈 2. MySQL DDL은 롤백되지 않는다

마이그레이션이 중간에 실패하면 반쯤 적용된 채 남고 Flyway는 "실패" 상태가 된다. 파일을 문장 하나씩 쪼개고, 스냅샷과 고아 행 확인을 앞에 둔다. 실패하면 앱이 시작되지 않으므로 원인을 고친 뒤 `flyway_schema_history`의 실패 행을 지우고 재배포하거나 스냅샷으로 복원한다(4-5의 13번).

### 이슈 3. 가짜 id로 행을 넣던 테스트가 깨진다

FK가 생기면 없는 user·article id로 저장할 수 없다. 대부분의 테스트는 실제 사용자를 저장한다. `DuplicateViolationTest`는 목(mock)이라 영향이 없고, **`TokenServiceTest`**(`USER = 1L`, `OTHER_USER = 2L`)만 실제 사용자를 저장하게 고친다.

### 이슈 4. 상세 화면(GET)이 INSERT를 한다

열람 기록 때문에 `GET /articles/{id}`가 쓰기를 한다. 새로고침마다 한 줄이 쌓인다. 지금 규모에서는 문제가 아니고, 중복 제거는 분석하는 쪽에서 한다.

**리다이렉트 에코:** 상세 화면의 모든 POST(수정·메모·읽음 토글·단어 작업)는 `GET /articles/{id}`로 리다이렉트하므로, 각 행동 뒤에 `ARTICLE_VIEWED`가 한 줄 더 쌓인다. 지금은 받아들인다. 분석할 때 같은 글에서 다른 이벤트 직후의 VIEWED를 걸러낼 수 있다. 제대로 고치려면(리다이렉트가 아닌 GET에서만 기록) 데이터를 읽는 기능이 생길 때 한다.

### 한계 사항

- 위 리다이렉트 에코(이슈 4)로 `ARTICLE_VIEWED`가 실제 열람보다 많다.
- **과거 행동은 없다.** 이 변경이 배포된 시점부터 쌓인다.
- 탈퇴하면 그 사용자의 기록도 사라진다.
- `article_id`에는 FK가 없어서 지워진 글을 가리키는 행이 남는다(의도).
- 기록을 쓰는 서비스 메서드가 늘면 그만큼 기록 호출도 늘어난다(AOP로 자동화하지 않았다. 명시적인 쪽이 읽기 쉽다).

---

## 4. 설계

### 4-1. 마이그레이션 파일

| 파일 | 내용 |
| --- | --- |
| `V1__baseline.sql` | `user`, `article`, `vocabulary`, `email_token` 전체 구조(유니크 제약 포함, c-3 반영) |
| `V2__article_user_fk.sql` | `article.user_id` → `user(id)` `ON DELETE CASCADE` |
| `V3__vocabulary_article_fk.sql` | `vocabulary.article_id` → `article(id)` `ON DELETE CASCADE` |
| `V4__email_token_user_fk.sql` | `email_token.user_id` → `user(id)` `ON DELETE CASCADE` |
| `V5__user_event.sql` | `user_event` 생성 |

### 4-2. `user_event`

```sql
CREATE TABLE user_event (
  id         BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
  user_id    BIGINT      NOT NULL,
  article_id BIGINT      NOT NULL,
  event_type VARCHAR(30) NOT NULL,
  created_at DATETIME(6) NOT NULL,
  CONSTRAINT fk_user_event_user FOREIGN KEY (user_id) REFERENCES `user` (id) ON DELETE CASCADE,
  KEY idx_user_event_user_created (user_id, created_at),
  KEY idx_user_event_article (article_id, event_type)
);
```

- `event_type`는 문자열이다. 종류를 추가해도 테이블 변경이 없다.
- `created_at`은 기존 `Clock`(Asia/Seoul)으로 찍는다.

### 4-3. 기록하는 행동 11종

| 종류 | 언제 | 기록 지점 |
| --- | --- | --- |
| `ARTICLE_SAVED` | 글 저장 | `ArticleService.create` |
| `ARTICLE_VIEWED` | 글 상세 열람 | 상세용 서비스 메서드(내 글일 때만) |
| `ARTICLE_MARKED_READ` / `ARTICLE_MARKED_UNREAD` | 읽음 토글 후의 상태 | `ArticleService.toggleRead` |
| `ARTICLE_EDITED` | 제목·URL·카테고리 수정 | `ArticleService.updateArticle` |
| `MEMO_UPDATED` | 메모 수정 | `ArticleService.updateMemo` |
| `ARTICLE_DELETED` | 글 삭제 | `ArticleService.deleteArticle` |
| `WORD_ADDED` | 단어 추가 | `VocabularyService.addVocabulary` |
| `WORD_MEMORIZED` / `WORD_UNMEMORIZED` | 외움 토글 후의 상태. 팝업의 외움 처리 포함 | `toggleMemorized`, `memorize` |
| `WORD_DELETED` | 단어 단건 삭제 | `VocabularyService.deleteVocabulary` |

- **기록하지 않는 항목:** 목록 조회, 로그인, 마이페이지, 탈퇴, 글 삭제에 딸려 지워지는 단어(`ARTICLE_DELETED`가 대신한다), 남의 리소스 접근(404).
- 단어 이벤트의 `article_id`는 단어가 속한 글의 id다.

### 4-4. 설정과 테스트 구조

- `application.properties`: `spring.jpa.hibernate.ddl-auto=validate`. Flyway는 기본값(`classpath:db/migration`).
- `application-test.properties`: `create-drop` 제거. Testcontainers MySQL에 Flyway가 V1~V5를 실행하고 Hibernate가 `validate`한다.
- 로컬: 기존 로컬 DB는 지우고 다시 만든다(개발 데이터).

### 4-5. 배포 순서 (운영 DB)

**전제:** c-3의 SQL이 운영에 적용된 상태(완료).

1. **RDS 스냅샷** (가장 먼저. 앱이 아직 쓰는 중이다)
2. 구조 확인: `SHOW CREATE TABLE`로 `user`, `article`, `vocabulary`, `email_token`을 확인하고 V1과 대조
3. 고아 행 조회

```sql
SELECT v.id FROM vocabulary v LEFT JOIN article a ON a.id = v.article_id WHERE a.id IS NULL;
SELECT a.id FROM article a LEFT JOIN `user` u ON u.id = a.user_id WHERE u.id IS NULL;
SELECT t.id FROM email_token t LEFT JOIN `user` u ON u.id = t.user_id WHERE u.id IS NULL;
```

4. 고아 행 정리: 결과를 **눈으로 확인한 뒤** 단어 → 글 → 토큰 순으로 `DELETE`한다. `article.user_id`가 NULL인 글은 주인을 알 수 없으니 자동 삭제하지 않고 직접 판단한다.
5. **앱 중지**
6. **고아 행 조회를 한 번 더**(3번의 SQL 3개). 중지 전에 새 고아 행이 생겼을 수 있다. 결과가 비어야 한다.
7. **RDS 스냅샷을 한 번 더**(앱이 멈춘 뒤 상태)
8. 서버 설정에서 `ddl-auto`, `show-sql` 제거(프로필 파일이 `application.properties`의 `validate`를 덮어쓴다). 파일만 보지 말고 환경 변수(`SPRING_JPA_HIBERNATE_DDL_AUTO`, `SPRING_JPA_SHOW_SQL`)와 서비스 유닛·시작 스크립트의 `-D` JVM 인자도 확인한다. 서버 `~/application.properties`에 `spring.flyway.baseline-on-migrate=true`, `spring.flyway.baseline-version=1` 추가
9. 새 버전 배포. 시작할 때 V2~V5가 실행된다.
10. 확인: `SELECT * FROM flyway_schema_history;`, `SHOW CREATE TABLE`, 시작 로그
11. **8번에 넣은 baseline 두 줄 제거**(다음 재시작부터 필요 없다)
12. 동작 확인(테스트 계정): 글 저장·열람·삭제 후 `user_event` 행 확인, 탈퇴 후 행 삭제 확인
13. **마이그레이션이 중간에 실패했다면:** 앱은 시작되지 않는다. Flyway CLI·Gradle 플러그인이 없고 Spring Boot가 `repair`를 실행하지 않으므로 직접 복구한다. 반쯤 적용된 변경이 있으면 손으로 되돌리고, 원인(예: 남은 고아 행)을 고친 뒤 `DELETE FROM flyway_schema_history WHERE success = 0;` 하고 재배포한다. 또는 스냅샷으로 복원한다. V2 뒤에 V3이 실패한 경우 V2의 FK는 남아 있어도 괜찮다(이전 jar도 그 구조로 동작한다).

---

## 5. Task 순서

1. Flyway 의존성, V1, 테스트 설정을 Flyway + `validate`로 전환. 기존 테스트가 그대로 통과해야 한다.
2. V2~V4(FK). 가짜 id를 쓰는 테스트 수정. CASCADE 테스트
3. V5, `UserEvent` 엔티티·`UserEventRecorder`
4. 서비스에 기록 지점 11곳 (TDD: 지점마다 실패하는 테스트부터)
5. 설정 정리(`show-sql`, `.example`), 개인정보처리방침, CLAUDE.md·README·백로그 갱신

---

## 6. 테스트

- 빈 MySQL에서 V1~V5가 통과하고 `validate`가 통과한다(= 컨텍스트가 뜬다).
- 사용자를 지우면 글·단어·토큰·`user_event`가 같이 지워진다.
- 글을 지우면 단어는 지워지고 `user_event`는 남는다.
- 11종이 각 동작에서 한 행씩 남는다. 읽음·외움 토글은 **토글 뒤의 상태**로 남는다.
- 남의 글에 접근하면(404) 기록이 남지 않는다.
- 기록 저장이 실패하면 원래 작업도 롤백된다.
- baseline 시나리오(이미 있는 DB에 편입)는 자동 테스트 대신 배포 순서 10번에서 직접 확인한다.

---

## 7. 별도로 체크해야 하는 일

- 배포 순서(4-5)의 1~4번과 6~7번은 직접 하며 정리 대상 행을 눈으로 확인한다.
- 로컬 DB 초기화(지우고 앱을 켜면 Flyway가 만든다).
- 개인정보처리방침 "이용 기록" 줄에 "저장·열람·읽음·단어 변경 같은 서비스 이용 행동(서비스 개선과 추천에 사용)"을 추가한다. 문구는 직접 확인한다.

---

## 8. 이후 사이클에서 처리해야 하는 이슈

- **d-2:** 토큰 원자적 소비, 팝업 소진 정책(UI 개편 전에 결정), 비밀번호 로그인 시도 제한
- **[v2 백로그](../../v2/backlog.md):** 영속 메일 큐와 재시도, IP 단위 요청 제한, 다른 기기 세션 종료
- **v2-2·v2-4:** `user_event`를 읽는 추천·평가. 그때 `url_key`와 연결하고, 보관 기간과 중복 제거를 정한다.
- 팝업 노출 기록(`WORD_POPUP_SHOWN` 등)은 d-2의 팝업 정책이 정해지면 추가한다.

---

## 9. 위험

- **운영 DB 변경:** V1이 운영 구조와 다르면 이후 변경이 어긋난다. 스냅샷 후 대조하고 `validate`로 확인한다.
- **마이그레이션 중간 실패:** DDL은 롤백되지 않는다. 문장 단위로 쪼갰고, 복구는 `flyway_schema_history`의 실패 행을 직접 지우고 재배포하거나 스냅샷 복원이다(4-5의 13번).
- **고아 행 삭제:** 되돌릴 수 없다. 스냅샷 이후에, 조회 결과를 확인하고 한다.
- **기록 실패가 사용자 작업을 막는다:** 의도한 선택이다. 기록 테이블 장애가 곧 서비스 장애가 된다.
- **쓰기 증가:** 열람마다 INSERT가 생긴다. 지금 규모에서는 무시할 수 있다.

---

## 10. 완료 기준

1. 빈 DB에서 V1~V5가 실행되고, 앱이 `validate`로 시작된다(테스트).
2. FK 3개가 있고, CASCADE가 동작한다(테스트).
3. 11종 행동이 기록되고, 남의 리소스 접근은 기록되지 않는다(테스트).
4. 탈퇴하면 `user_event`도 지워진다(테스트).
5. 기존 테스트가 모두 통과하고 CI(`code-quality`)가 통과한다.
6. 운영 DB가 baseline으로 편입됐고 `flyway_schema_history`에 V2~V5가 있다.
7. `ddl-auto=validate`, `show-sql` 정리, 개인정보처리방침 갱신이 반영돼 있다.
8. README의 d-1 상태와 d-2·백로그 항목이 갱신돼 있다.
