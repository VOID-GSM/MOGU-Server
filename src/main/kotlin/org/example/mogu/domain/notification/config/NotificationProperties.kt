package org.example.mogu.domain.notification.config

import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import java.time.Clock
import java.time.Duration
import java.time.LocalDateTime
import java.time.ZoneId

@ConfigurationProperties("mogu.notifications")
data class NotificationProperties(
    val zone: ZoneId = ZoneId.of("Asia/Seoul"),
    val groupBuyDeadlineLead: Duration = Duration.ofHours(24),
    val favoriteDeadlineLead: Duration = Duration.ofHours(24),
    val paymentDeadlineLead: Duration = Duration.ofHours(6),
) {
    init {
        require(listOf(groupBuyDeadlineLead, favoriteDeadlineLead, paymentDeadlineLead).all {
            !it.isNegative && !it.isZero
        }) { "Notification lead times must be positive" }
    }

    fun now(clock: Clock = Clock.systemUTC()): LocalDateTime = LocalDateTime.ofInstant(clock.instant(), zone)
}

@Configuration(proxyBeanMethods = false)
class NotificationClockConfig {
    @Bean
    fun notificationClock(): Clock = Clock.systemDefaultZone()
}
