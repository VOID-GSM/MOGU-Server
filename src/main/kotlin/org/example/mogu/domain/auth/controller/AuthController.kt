package org.example.mogu.domain.auth.controller

import jakarta.validation.Valid
import org.example.mogu.domain.auth.dto.request.LoginUrlRequest
import org.example.mogu.domain.auth.dto.request.RefreshTokenRequest
import org.example.mogu.domain.auth.dto.request.TokenExchangeRequest
import org.example.mogu.domain.auth.service.AuthService
import org.example.mogu.domain.auth.service.TokenService
import org.example.mogu.global.security.userId
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/auth")
class AuthController(
    private val authService: AuthService,
    private val tokenService: TokenService,
) {
    @PostMapping("/datagsm")
    fun createLoginUrl(@Valid @RequestBody request: LoginUrlRequest) =
        authService.createLoginUrl(request.redirectUri, request.nonceHash)

    @GetMapping("/datagsm/callback")
    fun callback(
        @RequestParam(required = false) code: String?,
        @RequestParam(required = false) state: String?,
        @RequestParam(required = false) error: String?,
    ): ResponseEntity<Void> = ResponseEntity.status(HttpStatus.FOUND)
        .header(HttpHeaders.LOCATION, authService.handleCallback(code, state, error))
        .build()

    @PostMapping("/token")
    fun exchangeToken(@Valid @RequestBody request: TokenExchangeRequest) =
        authService.exchangeToken(request.code, request.nonce)

    @PostMapping("/refresh")
    fun refresh(@Valid @RequestBody request: RefreshTokenRequest) = tokenService.refresh(request.refreshToken)

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun logout(auth: Authentication, @Valid @RequestBody request: RefreshTokenRequest) {
        tokenService.logout(auth.userId(), request.refreshToken)
    }
}
