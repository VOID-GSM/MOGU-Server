package org.example.mogu.domain.notification.service

import org.example.mogu.domain.notification.dto.response.NotificationListResponse
import org.example.mogu.domain.notification.exception.NotificationNotFoundException
import org.example.mogu.domain.notification.repository.NotificationRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.LocalDateTime

private const val PAGE_SIZE = 20

@Service
@Transactional(readOnly = true)
class NotificationService(
    private val repository: NotificationRepository,
    private val notificationClock: Clock,
) {
    fun getList(userId: Long, cursor: Long?): NotificationListResponse {
        val found = repository.findPage(userId, cursor, PAGE_SIZE + 1)
        val items = found.take(PAGE_SIZE)
        return NotificationListResponse(items, if (found.size > PAGE_SIZE) items.last().id else null)
    }

    @Transactional
    fun markRead(userId: Long, notificationId: Long) {
        if (repository.markRead(userId, notificationId, LocalDateTime.now(notificationClock)) == 0 &&
            !repository.exists(userId, notificationId)
        ) {
            throw NotificationNotFoundException()
        }
    }

    @Transactional
    fun markAllRead(userId: Long) = repository.markAllRead(userId, LocalDateTime.now(notificationClock))
}
