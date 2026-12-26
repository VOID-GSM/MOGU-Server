package org.example.mogu.domain.user.dto.request

import jakarta.validation.constraints.NotNull
import org.example.mogu.domain.groupbuy.entity.Category
import org.example.mogu.domain.notification.entity.NotificationType

data class UpdateNotificationSettingsRequest(
    val pushEnabled: Boolean? = null,
    val subscribedCategories: Set<Category>? = null,
    val typeEnabled: Map<NotificationType, @NotNull Boolean>? = null,
)
