package org.example.mogu.domain.participation.service

import org.example.mogu.domain.groupbuy.entity.GroupBuy
import org.example.mogu.domain.groupbuy.exception.PickupSlotNotFoundException
import org.example.mogu.domain.groupbuy.repository.GroupBuyRepository
import org.example.mogu.domain.groupbuy.repository.PickupSlotRepository
import org.example.mogu.domain.groupbuy.repository.getGroupBuyForUpdate
import org.example.mogu.domain.participation.dto.request.ParticipationItemsRequest
import org.example.mogu.domain.participation.dto.request.SelectPickupSlotRequest
import org.example.mogu.domain.participation.dto.response.MyParticipationResponse
import org.example.mogu.domain.participation.dto.response.ParticipateResponse
import org.example.mogu.domain.participation.entity.Participation
import org.example.mogu.domain.participation.exception.AlreadyParticipatedException
import org.example.mogu.domain.participation.repository.ParticipationRepository
import org.example.mogu.domain.participation.repository.getMyParticipation
import org.example.mogu.domain.user.exception.UserNotFoundException
import org.example.mogu.domain.user.repository.UserRepository
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
@Transactional(readOnly = true)
class ParticipationService(
    private val participationRepository: ParticipationRepository,
    private val groupBuyRepository: GroupBuyRepository,
    private val pickupSlotRepository: PickupSlotRepository,
    private val userRepository: UserRepository,
) {
    @Transactional
    fun participate(userId: Long, groupBuyId: Long, request: ParticipationItemsRequest): ParticipateResponse {
        val user = userRepository.findByIdOrNull(userId) ?: throw UserNotFoundException()
        val groupBuy = groupBuyRepository.getGroupBuyForUpdate(groupBuyId)
        groupBuy.validateJoinable()
        if (participationRepository.existsByUserIdAndGroupBuyId(userId, groupBuyId)) {
            throw AlreadyParticipatedException()
        }

        val participation = Participation(user, groupBuy)
        participation.replaceItems(toOrderItems(groupBuy, request))
        return ParticipateResponse(participationRepository.save(participation).id)
    }

    fun getMyParticipation(userId: Long, groupBuyId: Long): MyParticipationResponse =
        MyParticipationResponse.from(participationRepository.getMyParticipation(userId, groupBuyId))

    @Transactional
    fun changeItems(userId: Long, groupBuyId: Long, request: ParticipationItemsRequest) {
        val groupBuy = groupBuyRepository.getGroupBuyForUpdate(groupBuyId)
        groupBuy.validateJoinable()
        participationRepository.getMyParticipation(userId, groupBuyId)
            .replaceItems(toOrderItems(groupBuy, request))
    }

    @Transactional
    fun cancel(userId: Long, groupBuyId: Long) {
        groupBuyRepository.getGroupBuyForUpdate(groupBuyId).validateJoinable()
        participationRepository.delete(participationRepository.getMyParticipation(userId, groupBuyId))
    }

    @Transactional
    fun reportPayment(userId: Long, groupBuyId: Long, paymentId: Long) {
        groupBuyRepository.getGroupBuyForUpdate(groupBuyId).validateNotCanceled()
        participationRepository.getMyParticipation(userId, groupBuyId).findPayment(paymentId).report()
    }

    @Transactional
    fun selectPickupSlot(userId: Long, groupBuyId: Long, request: SelectPickupSlotRequest) {
        groupBuyRepository.getGroupBuyForUpdate(groupBuyId)
        val participation = participationRepository.getMyParticipation(userId, groupBuyId)
        val slot = pickupSlotRepository.findByIdAndGroupBuyId(request.pickupSlotId, groupBuyId)
            ?: throw PickupSlotNotFoundException()
        participation.selectPickupSlot(slot)
    }

    private fun toOrderItems(groupBuy: GroupBuy, request: ParticipationItemsRequest) =
        request.items.map { groupBuy.findOrderableOption(it.optionId) to it.quantity }
}
