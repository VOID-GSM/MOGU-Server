package org.example.mogu.domain.groupbuy.dto.response

data class OrderSummaryResponse(
    val participantCount: Int,
    val options: List<OptionOrderSummary>,
    val totalAmount: Int,
)

data class OptionOrderSummary(
    val optionId: Long,
    val name: String,
    val quantity: Int,
    val amount: Int,
)

data class SettlementResponse(
    val participants: List<ParticipantSettlement>,
)

data class ParticipantSettlement(
    val participationId: Long,
    val userId: Long,
    val userName: String,
    val shippingShare: Int,
    val finalAmount: Int,
)