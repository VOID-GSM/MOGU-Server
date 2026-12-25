package org.example.mogu.domain.notification.dto.response

import org.example.mogu.domain.notification.entity.NotificationDestination
import org.example.mogu.domain.notification.entity.NotificationType
import java.time.LocalDateTime

data class NotificationResponse(
    val id: Long,
    val groupBuyId: Long?,
    val type: NotificationType,
    val message: String,
    val createdAt: LocalDateTime,
    val readAt: LocalDateTime?,
) {
    val destination: NotificationDestination
        get() = type.destination
}

data class NotificationListResponse(
    val items: List<NotificationResponse>,
    val nextCursor: Long?,
)
