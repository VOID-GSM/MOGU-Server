package org.example.mogu.domain.groupbuy.controller

import jakarta.validation.Valid
import org.example.mogu.domain.groupbuy.dto.request.PickupSlotRequest
import org.example.mogu.domain.groupbuy.service.PickupSlotService
import org.example.mogu.global.security.userId
import org.springframework.http.HttpStatus
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/group-buys/{groupBuyId}/pickup-slots")
class PickupSlotController(private val pickupSlotService: PickupSlotService) {
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun create(
        auth: Authentication,
        @PathVariable groupBuyId: Long,
        @Valid @RequestBody request: PickupSlotRequest,
    ) = pickupSlotService.create(auth.userId(), groupBuyId, request)

    @GetMapping
    fun getSlots(auth: Authentication, @PathVariable groupBuyId: Long) =
        pickupSlotService.getSlots(auth.userId(), groupBuyId)
}
