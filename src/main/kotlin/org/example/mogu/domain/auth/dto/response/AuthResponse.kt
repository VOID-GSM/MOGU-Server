package org.example.mogu.domain.auth.dto.response

data class LoginUrlResponse(val url: String)

data class TokenResponse(
    val accessToken: String,
    val refreshToken: String,
    val accessTokenExpiresIn: Long,
)

data class SignInResult(val tokens: TokenResponse, val isNewUser: Boolean)