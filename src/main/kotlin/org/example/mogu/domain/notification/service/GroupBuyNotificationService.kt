package org.example.mogu.domain.notification.service

import org.example.mogu.domain.groupbuy.entity.GroupBuy
import org.example.mogu.domain.notification.config.NotificationProperties
import org.example.mogu.domain.notification.entity.NotificationType
import org.example.mogu.domain.notification.repository.CategoryNotificationQueue
import org.example.mogu.domain.notification.repository.NotificationAudienceRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional

@Service
@Transactional(propagation = Propagation.MANDATORY)
class GroupBuyNotificationService(
    private val queue: CategoryNotificationQueue,
    private val audience: NotificationAudienceRepository,
    private val publisher: NotificationPublisher,
    private val properties: NotificationProperties,
) {
    fun onCreated(groupBuy: GroupBuy) = queue.enqueue(groupBuy.id, groupBuy.category, properties.now())

    fun onCanceled(groupBuyId: Long) {
        publisher.publish(
            groupBuyId, NotificationType.GROUP_BUY_CANCELED,
            audience.participants(groupBuyId), "참여한 공구가 취소되었습니다.",
        )
    }
}
