package org.example.mogu.global.security

import org.springframework.boot.context.properties.ConfigurationProperties
import java.time.Duration

@ConfigurationProperties("mogu.jwt")
data class JwtProperties(
    val secret: String,
    val accessTokenTtl: Duration = Duration.ofHours(1),
    val refreshTokenTtl: Duration = Duration.ofDays(14),
)
