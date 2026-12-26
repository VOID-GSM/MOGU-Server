package org.example.mogu.domain.groupbuy.service

import org.example.mogu.domain.groupbuy.dto.request.PickupSlotRequest
import org.example.mogu.domain.groupbuy.dto.response.PickupSlotResponse
import org.example.mogu.domain.groupbuy.entity.PickupSlot
import org.example.mogu.domain.groupbuy.exception.NotGroupBuyParticipantException
import org.example.mogu.domain.groupbuy.repository.GroupBuyRepository
import org.example.mogu.domain.groupbuy.repository.PickupSlotRepository
import org.example.mogu.domain.groupbuy.repository.getGroupBuy
import org.example.mogu.domain.groupbuy.repository.getOwnedGroupBuy
import org.example.mogu.domain.participation.repository.ParticipationRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
@Transactional(readOnly = true)
class PickupSlotService(
    private val groupBuyRepository: GroupBuyRepository,
    private val pickupSlotRepository: PickupSlotRepository,
    private val participationRepository: ParticipationRepository,
) {
    @Transactional
    fun create(userId: Long, groupBuyId: Long, request: PickupSlotRequest): PickupSlotResponse {
        val groupBuy = groupBuyRepository.getOwnedGroupBuy(groupBuyId, userId)
        val slot = PickupSlot(groupBuy, request.startAt, request.endAt, request.location)
        return PickupSlotResponse.from(pickupSlotRepository.save(slot))
    }

    fun getSlots(userId: Long, groupBuyId: Long): List<PickupSlotResponse> {
        val groupBuy = groupBuyRepository.getGroupBuy(groupBuyId)
        val allowed = groupBuy.owner.id == userId ||
                participationRepository.existsByUserIdAndGroupBuyId(userId, groupBuyId)
        if (!allowed) throw NotGroupBuyParticipantException()

        return pickupSlotRepository.findAllByGroupBuyIdOrderByStartAt(groupBuyId).map(PickupSlotResponse::from)
    }
}
