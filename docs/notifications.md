# Notifications 연동

알림함은 기존 JWT 인증과 `GET/PATCH /users/me/notification-settings`를 사용한다. 알림 종류별 설정은 PATCH의 `typeEnabled`에 보낼 항목만 넣는다. 누락된 유형은 기존 설정을 유지하고, 새 유형의 초기값은 활성화다. `PAYMENT_REQUEST: false`는 400을 반환한다. `pushEnabled`는 외부 푸시 설정이며 알림함 저장에는 적용하지 않는다.

## 알림 목적지

`GET /notifications`의 각 항목은 알림 유형에 따른 `destination`을 반환한다.

| 알림 유형 | `destination` | `groupBuyId` | 이동 대상 |
|---|---|---|---|
| `CATEGORY_NEW_GROUP_BUY`, `GROUP_BUY_CANCELED`, `GROUP_BUY_DEADLINE_REMINDER`, `FAVORITE_DEADLINE_REMINDER`, `PAYMENT_REQUEST`, `PAYMENT_CONFIRMED`, `PAYMENT_REJECTED` | `GROUP_BUY_DETAIL` | 공구 ID | 공구 상세 |
| `OWNER_PAYMENT_REVIEW_REMINDER` | `OWNER_PENDING_PAYMENTS` | `null` | 개설자의 미확인 입금 목록 |

클라이언트는 `destination`에 따라 이동 경로를 선택한다. 특정 공구의 미확인 입금은 개설자 참여 목록의 `paymentStatus=REPORTED` 필터로 조회한다.

## 배치 설정

| 설정 | 기본값 | 동작 |
|---|---|---|
| `mogu.notifications.category-cron` | `0 0 * * * *` | 정각마다 등록 대기열 처리. 모집 중이며 기한이 남은 공구에 대해 등록 시 카테고리와 배치 시점 구독 여부를 적용한다. 종료된 공구는 대기열에서 제거한다. |
| `mogu.notifications.deadline-cron` | `0 * * * * *` | 매분 모집 중이고 아직 기한이 지나지 않은 공구 확인 |
| `mogu.notifications.group-buy-deadline-lead` | `24h` | 참여자와 개설자 대상. 같은 공구의 같은 마감 시각에 한 번 처리한다. |
| `mogu.notifications.favorite-deadline-lead` | `24h` | 미참여 찜 사용자 대상. 같은 공구의 같은 마감 시각에 한 번 처리한다. |
| `mogu.notifications.owner-payment-cron` | `0 */15 9-23 * * *` | 오전 9시부터 15분마다 확인한다. `REPORTED` 입금이 남은 개설자당 날짜별 한 건을 발행한다. |

배치 실행, 모집 기한 비교, 개설자 알림의 날짜, 알림 생성·읽음 시각에 JVM 기본 시간대를 사용한다. 마감 임박 범위 안에서 생성된 공구는 다음 배치에서 처리하며, 공구 행 잠금 후 현재 시각으로 마감을 다시 확인한다. 카테고리 작업은 DB 대기열에 남으므로 다음 배치에서 재시도할 수 있다. 개설자 일일 배치는 오전 9시 실행을 놓쳐도 그날 다음 실행에서 발행할 수 있으며, 지난 날짜는 소급 발행하지 않는다.

## 업무 이벤트 발행

`NotificationPublisher.publish`를 업무 변경과 같은 쓰기 트랜잭션에서 호출한다. 공구의 상태·참여·입금을 읽고 변경하는 호출부는 기존 공구 행 잠금 규칙을 따른다. 수신자와 메시지는 해당 업무를 처리하는 서비스가 전달한다. 공구당 일회성 이벤트는 기본 `occurrence`를 사용한다. 반복되는 입금 결정 등은 입금 ID와 동일 업무 변경을 식별하는 안정적인 값을 조합한다. 중복 호출은 이미 등록한 이벤트를 재생성하지 않으며, 업무 트랜잭션이 롤백되면 이벤트 키와 알림도 함께 롤백된다.

개설자가 입금 신고를 확인하거나 반려하면 참여자에게 `PAYMENT_CONFIRMED` 또는 `PAYMENT_REJECTED`를 발행한다. 반려 후 다시 신고한 건은 새 결정 알림을 받을 수 있다.
