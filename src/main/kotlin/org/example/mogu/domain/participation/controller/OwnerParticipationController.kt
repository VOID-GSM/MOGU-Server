package org.example.mogu.domain.participation.controller

import jakarta.validation.Valid
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Positive
import org.example.mogu.domain.participation.dto.request.PaymentDecisionRequest
import org.example.mogu.domain.participation.dto.request.PickupStatusRequest
import org.example.mogu.domain.participation.dto.request.RecordRefundRequest
import org.example.mogu.domain.participation.entity.PaymentStatus
import org.example.mogu.domain.participation.service.OwnerParticipationService
import org.example.mogu.global.security.userId
import org.springframework.http.HttpStatus
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/v1/group-buys/{groupBuyId}/participations", "/group-buys/{groupBuyId}/participations")
class OwnerParticipationController(private val service: OwnerParticipationService) {
    @GetMapping
    fun getList(
        auth: Authentication,
        @PathVariable groupBuyId: Long,
        @RequestParam paymentStatus: PaymentStatus?,
        @RequestParam pickedUp: Boolean?,
        @RequestParam @Positive cursor: Long?,
        @RequestParam(defaultValue = "20") @Positive @Max(50) size: Int,
    ) = service.getList(auth.userId(), groupBuyId, paymentStatus, pickedUp, cursor, size)

    @PatchMapping("/{participationId}/payments/{paymentId}")
    fun decidePayment(
        auth: Authentication,
        @PathVariable groupBuyId: Long,
        @PathVariable participationId: Long,
        @PathVariable paymentId: Long,
        @Valid @RequestBody request: PaymentDecisionRequest,
    ) = service.decidePayment(auth.userId(), groupBuyId, participationId, paymentId, requireNotNull(request.status))

    @PostMapping("/{participationId}/cancellation")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun cancel(auth: Authentication, @PathVariable groupBuyId: Long, @PathVariable participationId: Long) {
        service.cancel(auth.userId(), groupBuyId, participationId)
    }

    @PostMapping("/{participationId}/refunds")
    @ResponseStatus(HttpStatus.CREATED)
    fun recordRefund(
        auth: Authentication,
        @PathVariable groupBuyId: Long,
        @PathVariable participationId: Long,
        @Valid @RequestBody request: RecordRefundRequest,
    ) = service.recordRefund(auth.userId(), groupBuyId, participationId, requireNotNull(request.paymentId))

    @PutMapping("/{participationId}/pickup-status")
    fun changePickupStatus(
        auth: Authentication,
        @PathVariable groupBuyId: Long,
        @PathVariable participationId: Long,
        @Valid @RequestBody request: PickupStatusRequest,
    ) = service.changePickupStatus(auth.userId(), groupBuyId, participationId, requireNotNull(request.pickedUp))
}
