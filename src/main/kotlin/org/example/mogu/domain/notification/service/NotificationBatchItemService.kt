package org.example.mogu.domain.notification.service

import org.example.mogu.domain.groupbuy.entity.GroupBuyStatus
import org.example.mogu.domain.groupbuy.repository.GroupBuyRepository
import org.example.mogu.domain.notification.config.NotificationProperties
import org.example.mogu.domain.notification.entity.NotificationType
import org.example.mogu.domain.notification.repository.CategoryNotificationQueue
import org.example.mogu.domain.notification.repository.NotificationAudienceRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.Duration
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

private val deadlineOccurrenceFormat = DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ss.SSSSSS")

@Service
class NotificationBatchItemService(
    private val groupBuyRepository: GroupBuyRepository,
    private val audience: NotificationAudienceRepository,
    private val categoryQueue: CategoryNotificationQueue,
    private val publisher: NotificationPublisher,
    private val properties: NotificationProperties,
    private val notificationClock: Clock,
) {
    @Transactional
    fun publishCategory(groupBuyId: Long) {
        val groupBuy = groupBuyRepository.findByIdForUpdate(groupBuyId) ?: return
        val category = categoryQueue.lockCategory(groupBuyId) ?: return
        if (groupBuy.status == GroupBuyStatus.RECRUITING && groupBuy.deadline > LocalDateTime.now(notificationClock)) {
            publisher.publish(
                groupBuyId, NotificationType.CATEGORY_NEW_GROUP_BUY,
                audience.subscribers(category), "구독한 카테고리에 새 공구가 등록되었습니다.",
                now = properties.now(notificationClock),
            )
        }
        categoryQueue.remove(groupBuy.id)
    }

    @Transactional
    fun publishDeadline(groupBuyId: Long, type: NotificationType, lead: Duration) {
        val groupBuy = groupBuyRepository.findByIdForUpdate(groupBuyId) ?: return
        val now = LocalDateTime.now(notificationClock)
        if (groupBuy.status != GroupBuyStatus.RECRUITING || groupBuy.deadline <= now || groupBuy.deadline > now.plus(lead)) return

        val (recipients, message) = when (type) {
            NotificationType.GROUP_BUY_DEADLINE_REMINDER ->
                (audience.participants(groupBuyId) + groupBuy.owner.id) to "참여하거나 개설한 공구의 모집 마감이 다가옵니다."
            NotificationType.FAVORITE_DEADLINE_REMINDER ->
                audience.favoritesWithoutParticipation(groupBuyId) to "찜한 공구의 모집 마감이 다가옵니다."
            else -> error("Unsupported group buy deadline notification type: $type")
        }
        publisher.publish(
            groupBuyId, type, recipients, message, groupBuy.deadline.format(deadlineOccurrenceFormat),
            properties.now(notificationClock),
        )
    }
}
