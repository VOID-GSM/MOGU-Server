package org.example.mogu.domain.notification.entity

enum class NotificationType(
    val destination: NotificationDestination = NotificationDestination.GROUP_BUY_DETAIL,
    val mandatory: Boolean = false,
) {
    CATEGORY_NEW_GROUP_BUY,
    GROUP_BUY_CANCELED,
    GROUP_BUY_DEADLINE_REMINDER,
    FAVORITE_DEADLINE_REMINDER,
    OWNER_PAYMENT_REVIEW_REMINDER(destination = NotificationDestination.OWNER_PENDING_PAYMENTS),
    PAYMENT_REQUEST(mandatory = true),
    PAYMENT_CONFIRMED,
    PAYMENT_REJECTED,
}
