package org.example.mogu.domain.participation.dto.response

import org.example.mogu.domain.groupbuy.entity.GroupBuyStatus
import org.example.mogu.domain.participation.entity.PaymentStatus
import java.time.Instant

data class OwnerParticipationListResponse(val items: List<OwnerParticipationResponse>, val nextCursor: Long?)

data class OwnerParticipationResponse(
    val id: Long,
    val participant: ParticipantResponse,
    val items: List<ParticipationItemResponse>,
    val finalAmount: Long?,
    val payment: OwnerPaymentResponse?,
    val pickupSlot: OwnerPickupSlotResponse?,
    val pickedUp: Boolean,
)

data class ParticipantResponse(val id: Long, val name: String)

data class OwnerPaymentResponse(val id: Long, val amount: Long, val status: PaymentStatus)

data class OwnerPickupSlotResponse(val id: Long, val startAt: Instant, val endAt: Instant, val location: String)

data class PaymentDecisionResponse(val id: Long, val status: PaymentStatus, val groupBuyStatus: GroupBuyStatus)

data class RefundResponse(val id: Long, val paymentId: Long, val amount: Long, val recordedAt: Instant)

data class PickupStatusResponse(val id: Long, val pickedUp: Boolean, val groupBuyStatus: GroupBuyStatus)
