package org.example.mogu.domain.groupbuy.controller

import org.example.mogu.domain.groupbuy.service.FavoriteService
import org.example.mogu.global.security.userId
import org.springframework.http.HttpStatus
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/group-buys/{groupBuyId}/favorites")
class FavoriteController(private val favoriteService: FavoriteService) {
    @PutMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun add(auth: Authentication, @PathVariable groupBuyId: Long) {
        favoriteService.add(auth.userId(), groupBuyId)
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun remove(auth: Authentication, @PathVariable groupBuyId: Long) {
        favoriteService.remove(auth.userId(), groupBuyId)
    }
}
