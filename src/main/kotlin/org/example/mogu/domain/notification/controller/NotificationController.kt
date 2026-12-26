package org.example.mogu.domain.notification.controller

import org.example.mogu.domain.notification.service.NotificationService
import org.example.mogu.global.security.userId
import org.springframework.http.HttpStatus
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/notifications")
class NotificationController(private val notificationService: NotificationService) {
    @GetMapping
    fun getList(auth: Authentication, @RequestParam cursor: Long?) =
        notificationService.getList(auth.userId(), cursor)

    @PatchMapping("/{notificationId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun markRead(auth: Authentication, @PathVariable notificationId: Long) {
        notificationService.markRead(auth.userId(), notificationId)
    }

    @PostMapping("/read-all")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun markAllRead(auth: Authentication) {
        notificationService.markAllRead(auth.userId())
    }
}
