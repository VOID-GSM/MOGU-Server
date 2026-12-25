package org.example.mogu.domain.user.controller

import jakarta.validation.Valid
import org.example.mogu.domain.user.dto.request.AgreeTermsRequest
import org.example.mogu.domain.user.dto.request.RegisterPushTokenRequest
import org.example.mogu.domain.user.dto.request.UpdateNotificationSettingsRequest
import org.example.mogu.domain.user.service.UserService
import org.example.mogu.global.security.userId
import org.springframework.http.HttpStatus
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/users/me")
class UserController(private val userService: UserService) {
    @GetMapping
    fun getMe(auth: Authentication) = userService.getMe(auth.userId())

    @GetMapping("/notification-settings")
    fun getNotificationSettings(auth: Authentication) = userService.getNotificationSettings(auth.userId())

    @PatchMapping("/notification-settings")
    fun updateNotificationSettings(auth: Authentication, @Valid @RequestBody request: UpdateNotificationSettingsRequest) =
        userService.updateNotificationSettings(auth.userId(), request)

    @PostMapping("/terms-agreement")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun agreeTerms(auth: Authentication, @Valid @RequestBody request: AgreeTermsRequest) {
        userService.agreeTerms(auth.userId())
    }

    @PostMapping("/push-tokens")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun registerPushToken(auth: Authentication, @Valid @RequestBody request: RegisterPushTokenRequest) {
        userService.registerPushToken(auth.userId(), request)
    }

    @GetMapping("/participations")
    fun getMyParticipations(auth: Authentication) = userService.getMyParticipations(auth.userId())

    @GetMapping("/group-buys")
    fun getMyGroupBuys(auth: Authentication) = userService.getMyGroupBuys(auth.userId())

    @GetMapping("/favorites")
    fun getMyFavorites(auth: Authentication) = userService.getMyFavorites(auth.userId())
}
