package org.example.mogu.domain.auth.dto.request

import jakarta.validation.constraints.NotBlank

data class LoginUrlRequest(val redirectUri: String? = null)

data class RefreshTokenRequest(@field:NotBlank val refreshToken: String)