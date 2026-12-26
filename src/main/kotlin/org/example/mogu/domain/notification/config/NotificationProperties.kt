package org.example.mogu.domain.notification.config

import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import java.time.Clock
import java.time.Duration

@ConfigurationProperties("mogu.notifications")
data class NotificationProperties(
    val groupBuyDeadlineLead: Duration = Duration.ofHours(24),
    val favoriteDeadlineLead: Duration = Duration.ofHours(24),
) {
    init {
        require(listOf(groupBuyDeadlineLead, favoriteDeadlineLead).all {
            !it.isNegative && !it.isZero
        }) { "Notification lead times must be positive" }
    }
}

@Configuration(proxyBeanMethods = false)
class NotificationClockConfig {
    @Bean
    fun notificationClock(): Clock = Clock.systemDefaultZone()
}
