package org.example.mogu.domain.notification.dto.response

import org.example.mogu.domain.notification.entity.NotificationType
import java.time.LocalDateTime

enum class NotificationDestination {
    GROUP_BUY_DETAIL,
    OWNER_PENDING_PAYMENTS,
}

data class NotificationResponse(
    val id: Long,
    val groupBuyId: Long?,
    val type: NotificationType,
    val message: String,
    val createdAt: LocalDateTime,
    val readAt: LocalDateTime?,
) {
    val destination: NotificationDestination
        get() = if (groupBuyId == null) NotificationDestination.OWNER_PENDING_PAYMENTS else NotificationDestination.GROUP_BUY_DETAIL
}

data class NotificationListResponse(
    val items: List<NotificationResponse>,
    val nextCursor: Long?,
)
