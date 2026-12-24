# v2-1 a-3 새 UI용 데이터 API 구현 계획

설계: [a3-data-api-brainstorming.md](../../brainstorming/v2-1/a3-data-api-brainstorming.md)

## 목표

새 디자인 화면(내 큐·글 상세·단어장·팝업·홈)이 쓸 데이터를 API에 채운다. 읽기 상태 3단계, 저장 시각, 단어 예문·수정, 전체 단어 목록, 홈 통계. 기존 Thymeleaf 화면은 그대로 동작한다.

## 접근

- 글에 `status`(대기·진행 중·완료), `created_at`, `completed_at`을 더하고, 단어에 `context_sentence`, `created_at`을 더한다. Flyway V9(글), V10(단어).
- 상태를 바꾸는 코드는 `ArticleService.changeStatus` 한 곳이다. 새 `PUT /api/articles/{id}/status`와 옛 Thymeleaf 읽음 토글이 둘 다 이걸 부른다.
- 홈 통계는 내 글·단어를 읽어 자바에서 서울 날짜별로 센다(DB 날짜 함수를 쓰지 않는다). 사람당 수백 건이라 충분하다.
- 전체 단어 목록도 내 단어를 읽어 자바에서 걸러내고 정렬한다.

## 공통 제약

- 커밋은 사용자 승인 후에 한다. 브랜치는 `feature/v2-1a3-data-api`(main에서 분기).
- 시각은 모두 서울 시각(`LocalDateTime.now(clock)`)으로 저장한다. 마이그레이션 SQL에서도 `NOW()`를 쓰지 않는다. JSON에는 오프셋 없는 서울 시각 문자열로 나간다.
- 만든 `V*.sql`은 고치지 않는다. 새 번호 V9, V10, V11을 쓴다(V7은 Java 마이그레이션이라 이미 쓰였다).
- 옛 데이터의 시각은 비어(null) 있을 수 있다. (응답·통계 코드에서 고려해야할 한계)
- 응답에 `userId`를 넣지 않는다. 남의 리소스는 404. `/api` 쓰기는 CSRF 필요.
- 기존 Thymeleaf 테스트가 전부 통과해야 한다.
- 검사: `./gradlew checkstyleMain spotbugsMain test`(Docker 필요).

## 주의해서 볼 곳

- 자정 직전·직후 시각이 올바른 날짜로 세어지는지(서울 기준).
- 같은 상태로 다시 보내도 `completed_at`이 덮이지 않고 이벤트도 안 남는지.
- 옛 글(시각 null)이 목록·상세·통계에서 오류를 내지 않는지.
- 단어 검색에서 `%`·`_`가 글자 그대로 취급되는지.
- 예문 500자 경계(500 통과, 501 거절)와 공백만 보낸 예문.

## Task 순서

| # | 내용 | 결과 |
|---|------|------|
| 1 | V9 마이그레이션, `Article` 상태·시각, `ArticleService.changeStatus`, 옛 토글 연결 | 상태·시각이 DB와 서비스에 생김 |
| 2 | 글 API: 응답 `status`·`createdAt`, `PUT /api/articles/{id}/status`, 최근 저장 순 | 글 API 완성 |
| 3 | V10 마이그레이션, 단어 예문·저장 시각, `PUT /api/vocabularies/{id}` | 단어 예문·수정 |
| 4 | `GET /api/vocabularies`(암기 여부·검색·정렬) | 전체 단어 목록 |
| 5 | `GET /api/stats/home` | 홈 통계 |
| 6 | 문서(README 상태, 설계 문서 보정) | 문서 |

Task 1이 가장 위험하다(DB 변경과 읽음 값 이전, 시간대). Task 5는 날짜 계산이 핵심이다.

## 배포 시 주의

- 시작할 때 Flyway가 V9, V10, V11을 적용한다. 배포 전에 RDS 스냅샷을 찍는다(a-1과 같다).
- 옛 앱으로 되돌리면 새 앱에서 바꾼 읽기 상태는 옛 앱에 보이지 않는다(옛 앱은 `is_read`만 읽는다). 새 컬럼은 모두 NULL 허용이거나 기본값이 있어 옛 앱의 저장은 깨지지 않는다.
- 프론트(b)가 나오기 전까지 새 API를 부르는 화면은 없다.

## 알려진 한계

- 옛 글·단어는 저장 시각이 없을 수 있고, 옛 완료 글은 완료 시각이 없을 수 있다. 과거 잔디는 비어 있다.
- 완료를 취소하면 그 글은 완료 통계에서 빠진다(현재 상태 기준).
- `totals`는 옛 글까지 센 전체이고 `days` 합은 시각이 있는 것만 센다. 합이 다를 수 있다.
- `is_read` 칸이 남는다(백로그).
