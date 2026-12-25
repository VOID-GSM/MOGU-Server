package org.example.mogu.domain.notification.service

import org.example.mogu.domain.notification.config.NotificationProperties
import org.example.mogu.domain.notification.entity.NotificationType
import org.example.mogu.domain.notification.repository.CategoryNotificationQueue
import org.example.mogu.domain.notification.repository.NotificationAudienceRepository
import org.example.mogu.domain.notification.repository.NotificationRepository
import org.slf4j.LoggerFactory
import org.springframework.dao.DataAccessException
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime

private const val BATCH_SIZE = 100
private val ownerPaymentStart = LocalTime.of(9, 0)

@Service
class NotificationBatchService(
    private val properties: NotificationProperties,
    private val notificationClock: Clock,
    private val categoryQueue: CategoryNotificationQueue,
    private val audience: NotificationAudienceRepository,
    private val items: NotificationBatchItemService,
    private val repository: NotificationRepository,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    fun publishCategories() {
        val now = LocalDateTime.now(notificationClock)
        processPages({ categoryQueue.findPending(now, it, BATCH_SIZE) }) { items.publishCategory(it) }
    }

    fun publishDeadlines() {
        val now = LocalDateTime.now(notificationClock)
        publishDeadlineType(NotificationType.GROUP_BUY_DEADLINE_REMINDER, properties.groupBuyDeadlineLead, now)
        publishDeadlineType(NotificationType.FAVORITE_DEADLINE_REMINDER, properties.favoriteDeadlineLead, now)
    }

    @Transactional
    fun publishOwnerPaymentReminders() {
        val now = LocalDateTime.now(notificationClock)
        if (now.toLocalTime() >= ownerPaymentStart) repository.insertOwnerPaymentReminders(now)
    }

    private fun publishDeadlineType(type: NotificationType, lead: Duration, now: LocalDateTime) {
        val until = now.plus(lead)
        processPages({ audience.deadlineCandidates(now, until, type, it, BATCH_SIZE) }) {
            items.publishDeadline(it, type, lead)
        }
    }

    private fun processPages(find: (Long) -> List<Long>, process: (Long) -> Unit) {
        var afterId = 0L
        do {
            val page = find(afterId)
            for (id in page) {
                try {
                    process(id)
                } catch (e: DataAccessException) {
                    log.warn("Could not process notification batch item for group buy {}", id, e)
                }
                afterId = id
            }
        } while (page.size == BATCH_SIZE)
    }
}
