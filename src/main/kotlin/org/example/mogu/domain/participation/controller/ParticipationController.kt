package org.example.mogu.domain.participation.controller

import jakarta.validation.Valid
import org.example.mogu.domain.participation.dto.request.ParticipationItemsRequest
import org.example.mogu.domain.participation.dto.request.SelectPickupSlotRequest
import org.example.mogu.domain.participation.service.ParticipationService
import org.example.mogu.global.security.userId
import org.springframework.http.HttpStatus
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/group-buys/{groupBuyId}/participations")
class ParticipationController(private val participationService: ParticipationService) {
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun participate(
        auth: Authentication,
        @PathVariable groupBuyId: Long,
        @Valid @RequestBody request: ParticipationItemsRequest,
    ) = participationService.participate(auth.userId(), groupBuyId, request)

    @GetMapping("/me")
    fun getMyParticipation(auth: Authentication, @PathVariable groupBuyId: Long) =
        participationService.getMyParticipation(auth.userId(), groupBuyId)

    @PatchMapping("/me")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun changeItems(
        auth: Authentication,
        @PathVariable groupBuyId: Long,
        @Valid @RequestBody request: ParticipationItemsRequest,
    ) {
        participationService.changeItems(auth.userId(), groupBuyId, request)
    }

    @DeleteMapping("/me")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun cancel(auth: Authentication, @PathVariable groupBuyId: Long) {
        participationService.cancel(auth.userId(), groupBuyId)
    }

    @PatchMapping("/me/payments/{paymentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun reportPayment(auth: Authentication, @PathVariable groupBuyId: Long, @PathVariable paymentId: Long) {
        participationService.reportPayment(auth.userId(), groupBuyId, paymentId)
    }

    @PutMapping("/me/pickup-slot")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun selectPickupSlot(
        auth: Authentication,
        @PathVariable groupBuyId: Long,
        @RequestBody request: SelectPickupSlotRequest,
    ) {
        participationService.selectPickupSlot(auth.userId(), groupBuyId, request)
    }
}
