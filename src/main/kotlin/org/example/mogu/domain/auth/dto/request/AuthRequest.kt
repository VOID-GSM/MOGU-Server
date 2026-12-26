package org.example.mogu.domain.auth.dto.request

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size

data class LoginUrlRequest(
    val redirectUri: String? = null,
    @field:Pattern(regexp = "^[0-9a-f]{64}$", message = "nonceHash는 소문자 hex 64자여야 합니다.")
    val nonceHash: String,
)

data class TokenExchangeRequest(
    @field:NotBlank val code: String,
    @field:NotBlank @field:Size(max = 128) val nonce: String,
)

data class RefreshTokenRequest(@field:NotBlank val refreshToken: String)
