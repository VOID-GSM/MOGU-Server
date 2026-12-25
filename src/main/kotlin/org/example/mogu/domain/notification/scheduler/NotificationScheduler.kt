package org.example.mogu.domain.notification.scheduler

import org.example.mogu.domain.notification.service.NotificationBatchService
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component

@Component
class NotificationScheduler(private val batch: NotificationBatchService) {
    @Scheduled(cron = "\${mogu.notifications.category-cron:0 0 * * * *}", zone = "\${mogu.notifications.zone:Asia/Seoul}")
    fun publishCategories() = batch.publishCategories()

    @Scheduled(cron = "\${mogu.notifications.deadline-cron:0 * * * * *}", zone = "\${mogu.notifications.zone:Asia/Seoul}")
    fun publishDeadlines() = batch.publishDeadlines()

    @Scheduled(cron = "\${mogu.notifications.owner-payment-cron:0 */15 9-23 * * *}", zone = "\${mogu.notifications.zone:Asia/Seoul}")
    fun publishOwnerPaymentReminders() = batch.publishOwnerPaymentReminders()
}
