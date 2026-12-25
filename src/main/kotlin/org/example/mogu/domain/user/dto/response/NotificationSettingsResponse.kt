package org.example.mogu.domain.user.dto.response

import org.example.mogu.domain.groupbuy.entity.Category
import org.example.mogu.domain.notification.entity.NotificationType
import org.example.mogu.domain.user.entity.User

data class NotificationSettingsResponse(
    val pushEnabled: Boolean,
    val subscribedCategories: Set<Category>,
    val typeEnabled: Map<NotificationType, Boolean>,
) {
    companion object {
        fun from(user: User) = NotificationSettingsResponse(
            user.pushEnabled, user.subscribedCategories.toSet(),
            NotificationType.entries.associateWith { it.mandatory || it !in user.disabledNotificationTypes },
        )
    }
}
