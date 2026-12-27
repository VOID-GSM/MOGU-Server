package org.example.mogu.global.config

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties("mogu.cors")
data class CorsProperties(val allowedOrigins: List<String>)
