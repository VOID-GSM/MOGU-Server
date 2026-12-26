package org.example.mogu.domain.groupbuy.service

import org.example.mogu.domain.groupbuy.dto.request.SettlementRequest
import org.example.mogu.domain.groupbuy.dto.response.OptionOrderSummary
import org.example.mogu.domain.groupbuy.dto.response.OrderSummaryResponse
import org.example.mogu.domain.groupbuy.dto.response.ParticipantSettlement
import org.example.mogu.domain.groupbuy.dto.response.SettlementResponse
import org.example.mogu.domain.groupbuy.repository.GroupBuyRepository
import org.example.mogu.domain.groupbuy.repository.getOwnedGroupBuy
import org.example.mogu.domain.groupbuy.repository.getOwnedGroupBuyForUpdate
import org.example.mogu.domain.participation.repository.ParticipationRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
@Transactional(readOnly = true)
class GroupBuyOrderService(
    private val groupBuyRepository: GroupBuyRepository,
    private val participationRepository: ParticipationRepository,
) {
    fun getOrderSummary(userId: Long, groupBuyId: Long): OrderSummaryResponse {
        val groupBuy = groupBuyRepository.getOwnedGroupBuy(groupBuyId, userId)
        val participations = participationRepository.findAllByGroupBuyIdOrderById(groupBuyId)
        val quantities = participations.flatMap { it.items }
            .groupBy({ it.option.id }, { it.quantity })
            .mapValues { it.value.sum() }

        val options = groupBuy.options.map { option ->
            val quantity = quantities[option.id] ?: 0
            OptionOrderSummary(option.id, option.name, quantity, option.price.toLong() * quantity)
        }
        return OrderSummaryResponse(participations.size, options, options.sumOf { it.amount })
    }

    @Transactional
    fun settle(userId: Long, groupBuyId: Long, request: SettlementRequest): SettlementResponse {
        val groupBuy = groupBuyRepository.getOwnedGroupBuyForUpdate(groupBuyId, userId)
        groupBuy.settle(request.finalShippingFee)

        val participations = participationRepository.findAllByGroupBuyIdOrderById(groupBuyId)
        val shares = groupBuy.shippingShares(participations.size)
        return SettlementResponse(
            participants = participations.zip(shares) { participation, share ->
                ParticipantSettlement(
                    participation.id, participation.user.id, participation.user.name, share, participation.settle(share),
                )
            },
        )
    }
}
