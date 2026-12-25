# Notifications 연동

알림함은 기존 JWT 인증과 `GET/PATCH /users/me/notification-settings`를 사용한다. 알림 종류별 설정은 PATCH의 `typeEnabled`에 보낼 항목만 넣는다. 누락된 유형은 기존 설정을 유지하고, 새 유형의 초기값은 활성화다. `PAYMENT_REQUEST: false`는 400을 반환한다. `pushEnabled`는 외부 푸시 설정이며 알림함 저장에는 적용하지 않는다.

## 알림 목적지

`GET /notifications`의 각 항목에 `destination`이 추가된다.

| `destination` | `groupBuyId` | 이동 대상 |
|---|---|---|
| `GROUP_BUY_DETAIL` | 기존과 동일한 공구 ID | 공구 상세 |
| `OWNER_PENDING_PAYMENTS` | `null` | 개설자의 미확인 입금 목록 |

V8에서 `notification.group_buy_id`는 `NULL`을 허용한다. 미확인 입금 알림은 저장할 때부터 공구 ID가 없으며, 공구 ID가 있는 알림에는 기존 외래 키가 적용된다. 클라이언트는 `destination`에 따라 이동 경로를 선택한다. 개설자 미확인 입금 목록 API와 화면 연결은 후속 작업이다.

## 배치 설정

| 설정 | 기본값 | 동작 |
|---|---|---|
| `mogu.notifications.zone` | `Asia/Seoul` | 배치 실행 시간대, 개설자 일일 알림의 날짜, 알림 시각. 모집 기한 비교는 기존 자동 마감과 같은 JVM 기본 시간대를 사용한다. |
| `mogu.notifications.category-cron` | `0 0 * * * *` | 정각마다 등록 대기열 처리. 모집 중이며 기한이 남은 공구에 대해 등록 시 카테고리와 배치 시점 구독 여부를 적용한다. 종료된 공구는 대기열에서 제거한다. |
| `mogu.notifications.deadline-cron` | `0 * * * * *` | 매분 모집 중이고 아직 기한이 지나지 않은 공구 확인 |
| `mogu.notifications.group-buy-deadline-lead` | `24h` | 참여자와 개설자 대상. 같은 공구의 같은 마감 시각에 한 번 처리한다. |
| `mogu.notifications.favorite-deadline-lead` | `24h` | 미참여 찜 사용자 대상. 같은 공구의 같은 마감 시각에 한 번 처리한다. |
| `mogu.notifications.owner-payment-cron` | `0 */15 9-23 * * *` | 오전 9시부터 15분마다 확인한다. `REPORTED` 입금이 남은 개설자당 설정된 시간대의 날짜별 한 건을 발행한다. |
| `mogu.notifications.payment-deadline-lead` | `6h` | 입금 기한 데이터가 추가되면 임박 배치에서 사용할 설정 |

마감 임박 범위 안에서 생성된 공구는 다음 배치에서 처리하며, 공구 행 잠금 후 실제 처리 시각으로 마감을 다시 확인한다. 카테고리 작업은 DB 대기열에 남으므로 다음 배치에서 재시도할 수 있다. 개설자 일일 배치는 오전 9시 실행을 놓쳐도 그날 다음 실행에서 발행할 수 있으며, 지난 날짜는 소급 발행하지 않는다. 기존의 오전 9시 단일 실행 cron 값을 별도로 설정한 환경은 15분 주기 기본값을 적용하려면 해당 설정을 제거하거나 갱신해야 한다.

## 후속 도메인 연동

`NotificationPublisher.publish`를 업무 변경과 같은 쓰기 트랜잭션에서 호출한다. 공구의 상태·참여·입금을 읽고 변경하는 호출부는 기존 공구 행 잠금 규칙을 따른다. 수신자와 메시지는 해당 업무를 처리하는 서비스가 전달한다. 공구당 일회성 이벤트는 기본 `occurrence`를 사용한다. 반복되는 입금 결정 등은 입금 ID와 동일 업무 변경을 식별하는 안정적인 값을 조합한다. 중복 호출은 이미 등록한 이벤트를 재생성하지 않으며, 업무 트랜잭션이 롤백되면 이벤트 키와 알림도 함께 롤백된다.

| 후속 이벤트 | 연결 지점과 선행 조건 |
|---|---|
| 목표 달성 | 참여 생성 또는 목표 달성을 판정하는 서비스에서 `GOAL_REACHED` 호출. 목표 인원 및 집계 기준이 필요하다. 발행기는 공구당 첫 이벤트만 받아들인다. |
| 모집 미달 확인·실패 | 공구 마감 서비스가 인원 미달과 개설자 결정을 관리하게 되면 `OWNER_DECISION_REQUIRED`, `RECRUITMENT_FAILED` 연결. 지금의 자동 마감은 일괄 `CLOSED` 처리다. |
| 주문 완료·배송·자동 참여 취소 | 각 업무 서비스에 전이가 추가되면 `ORDER_COMPLETED`, `SHIPPING`, `PARTICIPATION_AUTO_CANCELED` 발행. |
| 입금 확인·반려 | Participations 개설자 관리에서 입금 상태 전이 성공 후 `PAYMENT_CONFIRMED`, `PAYMENT_UNCONFIRMED` 연결. 현재는 확인·반려 엔티티 메서드만 있다. |
| 입금 요청·미입금 임박 | 정산 확정 금액과 계좌·기한의 원본이 마련되면 `PAYMENT_REQUEST` 발행. 임박 배치는 기한과 미입금 상태를 다시 확인하고 `PAYMENT_DEADLINE_REMINDER` 발행. |
| 상품 도착 | 도착 기록 서비스가 생기면 `ARRIVED` 발행. 기존 수령 슬롯 장소를 활용하고 슬롯 미선택자의 장소는 도메인에서 결정한다. |
