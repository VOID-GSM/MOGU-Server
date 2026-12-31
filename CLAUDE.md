# MOGU-Server

모구(MOGU) — 광주소프트웨어마이스터고 공동구매(공구) 플랫폼의 백엔드(VOID, `VOID-GSM`).  
모든 응답, 커밋 메시지, PR, 리뷰 코멘트, 사용자에게 보이는 예외 메시지는 한국어로 쓴다. 코드 식별자와 로그는 영어.

## 스택

| 항목 | 값 |
|------|-----|
| 언어 / 프레임워크 | Kotlin 2.4 / Spring Boot 4.2 (JDK 21), Gradle Kotlin DSL |
| 영속성 | Spring Data JPA, MySQL. 스키마는 Flyway(`src/main/resources/db/migration`), `ddl-auto=validate` |
| 보안 | Spring Security, OAuth2 Resource Server(자체 발급 JWT, HS256). `/health`·로그인·콜백·토큰 재발급만 permitAll, 나머지 authenticated |
| 그 외 | bean validation, Jackson 3(`jackson-module-kotlin`) |
| 테스트 | JUnit 5(`kotlin-test-junit5`) |

**Spring Boot 4 / Jackson 3 이다.** 3.x 시절 예제를 그대로 쓰지 않는다.
- Jackson 3 패키지는 `tools.jackson.*`. `com.fasterxml.jackson.databind` import 금지(어노테이션 `com.fasterxml.jackson.annotation`은 그대로).
- 스타터 이름이 3.x와 다르다(예: `spring-boot-starter-webmvc`). 의존성 추가 전 `build.gradle.kts`의 기존 이름 규칙을 확인한다.

## 명령어

- 컴파일: `./gradlew compileKotlin compileTestKotlin -q`
- 단일 테스트: `./gradlew test --tests "org.example.mogu.<패키지>.<클래스명>"`
- 빌드: `./gradlew build -x test`

## 설정과 시크릿

- 공통 설정은 `src/main/resources/application.properties`. 로컬 DB 계정·OAuth 시크릿은 루트의 `application-local.properties`(gitignore됨, `spring.config.import`로 선택 로드).
- 시크릿을 `application.properties`나 코드에 쓰지 않는다. 새 시크릿이 필요하면 키 이름만 알려주고 `application-local.properties`에 넣으라고 안내한다.
- DataGSM·JWT 값은 `application.properties`에서 환경 변수로 받는다: `DATAGSM_CLIENT_ID`, `DATAGSM_CLIENT_SECRET`, `DATAGSM_REDIRECT_URI`(기본값 로컬 콜백), `DATAGSM_FRONTEND_REDIRECT_URIS`(로그인 후 돌아갈 앱 주소 허용 목록, 쉼표 구분, 기본값 `mogu://login/callback,http://localhost:8081/login/callback`), `CORS_ALLOWED_ORIGINS`(웹 프론트 출처, 쉼표 구분, 기본값 `http://localhost:8081`), `JWT_SECRET`(32바이트 이상). 테스트는 `src/test/resources/application-test.properties`의 더미 값을 쓴다.

## 검증을 정직하게

- `MoguApplicationTests`(`@SpringBootTest`)는 로컬 MySQL이 없으면 실패한다. 이건 **"검증 못 함"** 이다. 통과도 코드 결함도 아니다.
- 컴파일 성공을 "테스트 통과"로 보고하지 않는다. 관련 테스트를 돌리지 않았으면 돌리지 않았다고 말한다.

## 패키지 구조

```
org.example.mogu
├── domain/<도메인>/{controller, scheduler, client, service, repository, entity, dto/request, dto/response, exception}
└── global/{config, exception, security}
```

새 기능은 해당 도메인 패키지 안에 둔다. 여러 도메인이 공유하는 것만 `global`에.

## 계층 역할

- **controller**: 요청/응답만. 비즈니스 로직 금지.
- **scheduler**: `@Scheduled`로 service를 호출만 한다. 트랜잭션·로직은 service에. 테스트는 Gradle이 `test` 프로필로 돌려 스케줄링이 꺼져 있으므로(`SchedulingConfig`) service 메서드를 직접 호출해 검증한다.
- **client**: 외부 API 호출과 응답 변환만. 실패는 도메인 예외로 바꿔 던진다.
- **service**: 비즈니스 로직. HTTP 객체(`HttpServletRequest`, `ResponseEntity`) 사용 금지.
- **repository**: DB 접근만.

## 코드 컨벤션

- 엔티티를 API 응답으로 직접 반환하지 않는다. DTO(`data class`)로 변환.
- 테이블명은 `@Table(name = "snake_case")`로 명시.
- 쓰기 서비스 메서드에는 `@Transactional`.
- 금액: 단가·배송비·수량 입력은 `Int`에 상한(`@Max`)을 두고, 곱하거나 더한 금액은 `Long`(`price.toLong() * quantity`)으로 계산한다. 금액 컬럼은 `bigint`. `Int`끼리 곱한 뒤 `toLong()`하면 이미 넘친 값이다 (#10)
- 불필요한 주석은 작성하지 않는다.

## 이 코드베이스의 함정

<!-- 실제로 버그·리뷰 지적이 나왔을 때만 한 줄씩 추가한다. 예: "쓰기 메서드 @Transactional 누락 → 변경이 저장 안 됨 (#12)" -->

- 엔티티는 `build.gradle.kts`의 `allOpen`으로 열려 있어야 한다. 빠지면 `final` 클래스라 프록시가 안 만들어져 `LAZY`가 조용히 즉시 로딩된다 (#5)
- `Authentication.userId()`는 `name`을 `users.id`로 읽는다. JWT `sub`에 `users.id`를 넣어 발급해야 하고, 외부 OAuth2 사용자 식별자가 `name`으로 들어오는 인증 경로를 열면 다른 회원으로 조회된다 (#5)
- 로그인 콜백에서 토큰을 리다이렉트 URL에 바로 싣지 않는다. 로그인 CSRF와 토큰 노출이 생긴다. 일회용 코드만 넘기고, 로그인을 시작한 앱이 가진 nonce와 함께 `POST /auth/token`으로 교환한다
- `LocalDateTime.now()`는 JVM 타임존을 따른다. 배포 환경은 `TZ=Asia/Seoul`(또는 `-Duser.timezone=Asia/Seoul`)로 고정한다 (#5)
- 참여 생성과 본인 참여의 옵션 변경·취소는 `RECRUITING`에서만 허용한다. 개설자 참여 취소는 정산 전에만 허용한다. 정산(`settle`) 때 저장한 `finalAmount`와 배송비 배분을 유지한다 (#4)
- `group_buy` 행을 읽고 판단해서 바꾸는 쓰기(참여·정산·상태 변경·수정·입금 신고)는 `getGroupBuyForUpdate`/`getOwnedGroupBuyForUpdate`로 읽는다. Hibernate는 바뀐 컬럼만이 아니라 모든 컬럼을 UPDATE하므로, 락 없이 읽으면 다른 요청이 바꾼 `status`를 옛 값으로 덮는다. 같은 트랜잭션에서 락 없이 먼저 읽어 두면 락 조회도 영속성 컨텍스트의 옛 상태를 돌려주므로 처음부터 락으로 읽는다 (#9)
- 공구 취소는 `RECRUITING`·`CLOSED`·`PAYMENT_COMPLETED`에서 허용하고, 송금 신고(`REPORTED`)가 남아 있으면 거부한다. 개설자는 `PAYMENT_COMPLETED`에서 주문 완료(`ORDER_COMPLETED`)를 기록하며 그때부터 수령 상태를 변경할 수 있다. 취소된 공구는 새 입금 신고와 수령 처리를 거부하며, 확인된 원입금에 전액 환불 완료 기록을 연결할 수 있다. 상태 변경·신고·수령·환불 검사는 같은 공구 행 락 안에서 수행한다 (#17)
- 공구 총 배송비(`shippingFee`)는 참여자가 생긴 뒤 올리지 않는다. 참여자가 있으면 `shippingFee`는 내리기만 가능하고, 최종 배송비는 `shippingFee` 이하로만 확정한다. 1인 몫(`÷ 참여자 수`)은 참여자가 빠지면 늘어날 수 있으므로, 상세와 가격 미리보기에 최대 1인 배송비(`maxShippingShare`: 정산 전엔 총 배송비, 정산 후엔 확정된 1인 몫)를 함께 내려준다 (#21, #32)
- 동시성 테스트에 `@Transactional`을 붙이면 다른 스레드가 준비 데이터를 못 본다. `TransactionTemplate`로 커밋하고 `@AfterEach`에서 그 테스트가 만든 행만 지운다. `deleteAll()`은 로컬 DB까지 비우므로 쓰지 않는다 (#9)
- 엔티티(컬럼·테이블·enum 값)를 바꾸면 `V<다음번호>__<설명>.sql`을 같은 PR에 넣는다. 이미 적용된 마이그레이션 파일은 수정하지 않는다(체크섬이 달라 기동 실패). `validate`는 테이블·컬럼·타입만 보고 유니크 키·NOT NULL·길이(`length`)는 보지 않으므로 `favorite`·`push_token`의 upsert가 기대는 유니크 키는 마이그레이션에서 직접 지켜야 한다 (#7)
- `@Enumerated(STRING)`은 MySQL `enum(...)` 컬럼이다. enum 상수를 추가하면 `ALTER TABLE ... MODIFY` 마이그레이션이 필요하다. 기존 값의 순서는 그대로 두고 새 값을 맨 뒤에 붙인다(중간에 끼우면 테이블을 다시 쓴다) (#7)
- Flyway 도입 전(`ddl-auto=update`)에 만든 로컬 DB는 히스토리 테이블이 없어 기동이 실패한다. `DROP DATABASE mogu; CREATE DATABASE mogu CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;` 후 다시 띄운다. `baseline-on-migrate`는 쓰지 않는다(옛 스키마에 남은 컬럼·제약을 `validate`가 못 잡는다) (#7)

## Git

- 브랜치: `<태그>/#<이슈번호>-<설명>` (예: `feat/#3-group-buy-create`). PR 대상은 `develop`. `main`은 배포할 때만.
  - 태그: feat, fix, style, refactor, docs, test, chore, rename, remove
- 커밋: `<type>: <한국어 설명> (#<이슈번호>)`
  - type: feat, fix, chore, refactor, docs, test
  - 커밋 하나 = 관심사 하나. `git add -A` 금지. 상세 규칙은 `commit` 스킬.
- PR: `.github/PULL_REQUEST_TEMPLATE.md` 섹션을 모두 채운다. 브랜치당 PR 하나.
- CI(`.github/workflows/ci.yml`)가 PR마다 MySQL을 띄워 빌드·테스트를 돌린다. CI가 실패한 PR은 merge하지 않는다.

### 확인 게이트

| 작업 | 조건 |
|------|------|
| 커밋 | 요청받았을 때만 ("이거 고쳐줘"는 커밋 요청이 아니다) |
| `git push`, PR 생성, 리뷰 게시 | 사용자 확인 후 |
| force push, push된 커밋 amend, `develop`/`main` 직접 커밋 | 절대 안 함 |

## 하네스

| 명령 | 하는 일 |
|------|--------|
| `/commit [이슈]` | 커밋 계획을 보여주고 확인받은 뒤 관심사별로 커밋 |
| `/open-pr [이슈] [--draft]` | 검증 → 커밋·PR 계획 확인 → 커밋·push·PR 생성(또는 갱신) |

자동 장치:
- Stop 훅: Kotlin 변경이 있으면 `compileKotlin compileTestKotlin`을 돌려 실패를 되돌려준다(`.claude/hooks/compile-check.sh`, 최대 3회). Windows에서는 Git Bash가 필요하다.
- permissions(실수 방지용이지 보안 경계가 아니다): 시크릿 파일 읽기(내장 Read 도구 기준, Bash `cat`은 못 막음), force push, `git add -A`/`git add .`는 거부. `git push`, `gh pr create`/`edit`는 매번 확인.
