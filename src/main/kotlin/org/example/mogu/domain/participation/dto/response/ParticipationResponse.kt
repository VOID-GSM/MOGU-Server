package org.example.mogu.domain.participation.dto.response

import org.example.mogu.domain.groupbuy.dto.response.PickupSlotResponse
import org.example.mogu.domain.participation.entity.Participation
import org.example.mogu.domain.participation.entity.ParticipationItem
import org.example.mogu.domain.participation.entity.Payment
import org.example.mogu.domain.participation.entity.PaymentStatus
import java.time.LocalDateTime

data class ParticipateResponse(val id: Long)

data class ParticipationItemResponse(
    val optionId: Long,
    val name: String,
    val price: Int,
    val quantity: Int,
    val amount: Long,
) {
    companion object {
        fun from(item: ParticipationItem) = ParticipationItemResponse(
            item.option.id, item.option.name, item.option.price, item.quantity, item.option.price.toLong() * item.quantity,
        )
    }
}

data class PaymentResponse(
    val id: Long,
    val amount: Long,
    val status: PaymentStatus,
    val reportedAt: LocalDateTime?,
) {
    companion object {
        fun from(payment: Payment) = PaymentResponse(payment.id, payment.amount, payment.status, payment.reportedAt)
    }
}

data class MyParticipationResponse(
    val id: Long,
    val groupBuyId: Long,
    val items: List<ParticipationItemResponse>,
    val itemsAmount: Long,
    val finalAmount: Long?,
    val pickupSlot: PickupSlotResponse?,
    val payments: List<PaymentResponse>,
) {
    companion object {
        fun from(participation: Participation) = MyParticipationResponse(
            id = participation.id,
            groupBuyId = participation.groupBuy.id,
            items = participation.items.map(ParticipationItemResponse::from),
            itemsAmount = participation.itemsAmount(),
            finalAmount = participation.finalAmount,
            pickupSlot = participation.pickupSlot?.let(PickupSlotResponse::from),
            payments = participation.payments.map(PaymentResponse::from),
        )
    }
}
