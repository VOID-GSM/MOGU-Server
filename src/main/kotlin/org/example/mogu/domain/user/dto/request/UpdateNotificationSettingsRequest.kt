package org.example.mogu.domain.user.dto.request

import org.example.mogu.domain.groupbuy.entity.Category

data class UpdateNotificationSettingsRequest(
    val pushEnabled: Boolean? = null,
    val subscribedCategories: Set<Category>? = null,
)