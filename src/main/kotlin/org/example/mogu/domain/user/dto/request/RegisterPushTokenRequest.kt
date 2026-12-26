package org.example.mogu.domain.user.dto.request

import jakarta.validation.constraints.NotBlank

data class RegisterPushTokenRequest(
    @field:NotBlank
    val token: String,
)
