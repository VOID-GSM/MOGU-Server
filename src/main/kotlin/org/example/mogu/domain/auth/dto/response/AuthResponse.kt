package org.example.mogu.domain.auth.dto.response

data class LoginUrlResponse(val url: String)

data class TokenResponse(
    val accessToken: String,
    val refreshToken: String,
    val accessTokenExpiresIn: Long,
)

data class TokenExchangeResponse(
    val accessToken: String,
    val refreshToken: String,
    val accessTokenExpiresIn: Long,
    val isNewUser: Boolean,
)

data class SignedInUser(val userId: Long, val isNewUser: Boolean)
