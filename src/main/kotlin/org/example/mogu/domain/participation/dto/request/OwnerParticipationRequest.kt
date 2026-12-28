package org.example.mogu.domain.participation.dto.request

import jakarta.validation.constraints.AssertTrue
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Positive
import org.example.mogu.domain.participation.entity.PaymentStatus

data class PaymentDecisionRequest(@field:NotNull val status: PaymentStatus?) {
    @get:AssertTrue(message = "입금 상태는 CONFIRMED 또는 REJECTED여야 합니다.")
    val isDecision: Boolean
        get() = status == PaymentStatus.CONFIRMED || status == PaymentStatus.REJECTED
}

data class RecordRefundRequest(@field:NotNull @field:Positive val paymentId: Long?)

data class PickupStatusRequest(@field:NotNull val pickedUp: Boolean?)
