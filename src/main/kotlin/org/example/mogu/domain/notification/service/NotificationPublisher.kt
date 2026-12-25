package org.example.mogu.domain.notification.service

import org.example.mogu.domain.notification.config.NotificationProperties
import org.example.mogu.domain.notification.entity.NotificationType
import org.example.mogu.domain.notification.repository.NotificationRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime

@Service
@Transactional(propagation = Propagation.MANDATORY)
class NotificationPublisher(
    private val repository: NotificationRepository,
    private val properties: NotificationProperties,
) {
    /**
     * 업무 변경과 같은 트랜잭션에서 호출한다. occurrence는 동일 업무 이벤트를 재시도해도 같은 값이어야 한다.
     * 공구당 일회성 이벤트는 기본값을 사용하고, 반복 이벤트는 입금 ID와 변경 번호 등으로 구분한다.
     */
    fun publish(
        groupBuyId: Long,
        type: NotificationType,
        recipientIds: Collection<Long>,
        message: String,
        occurrence: String = "once",
        now: LocalDateTime? = null,
    ) {
        val eventOccurrence = if (type == NotificationType.GOAL_REACHED) "once" else occurrence
        if (repository.claimEvent(groupBuyId, type, eventOccurrence)) {
            repository.insertForRecipients(
                groupBuyId, type, "$groupBuyId:$eventOccurrence", recipientIds, message, now ?: properties.now(),
            )
        }
    }
}
