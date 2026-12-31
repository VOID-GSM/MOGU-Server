package org.example.mogu.domain.groupbuy.service

import org.example.mogu.domain.groupbuy.dto.request.ChangeSoldOutRequest
import org.example.mogu.domain.groupbuy.dto.request.ChangeStatusRequest
import org.example.mogu.domain.groupbuy.dto.request.CreateGroupBuyRequest
import org.example.mogu.domain.groupbuy.dto.request.PricePreviewRequest
import org.example.mogu.domain.groupbuy.dto.request.UpdateGroupBuyRequest
import org.example.mogu.domain.groupbuy.dto.response.CreateGroupBuyResponse
import org.example.mogu.domain.groupbuy.dto.response.GroupBuyDetailResponse
import org.example.mogu.domain.groupbuy.dto.response.GroupBuyListResponse
import org.example.mogu.domain.groupbuy.dto.response.GroupBuySummaryResponse
import org.example.mogu.domain.groupbuy.dto.response.PricePreviewResponse
import org.example.mogu.domain.groupbuy.entity.Category
import org.example.mogu.domain.groupbuy.entity.GroupBuy
import org.example.mogu.domain.groupbuy.entity.GroupBuyStatus
import org.example.mogu.domain.groupbuy.exception.GroupBuyNotCancelableException
import org.example.mogu.domain.groupbuy.exception.InvalidGroupBuyStatusChangeException
import org.example.mogu.domain.groupbuy.repository.FavoriteRepository
import org.example.mogu.domain.groupbuy.repository.GroupBuyRepository
import org.example.mogu.domain.groupbuy.repository.getGroupBuy
import org.example.mogu.domain.groupbuy.repository.getOwnedGroupBuyForUpdate
import org.example.mogu.domain.notification.service.GroupBuyNotificationService
import org.example.mogu.domain.participation.entity.PaymentStatus
import org.example.mogu.domain.participation.repository.ParticipationRepository
import org.example.mogu.domain.user.exception.UserNotFoundException
import org.example.mogu.domain.user.repository.UserRepository
import org.springframework.data.domain.PageRequest
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime

private const val PAGE_SIZE = 20

@Service
@Transactional(readOnly = true)
class GroupBuyService(
    private val groupBuyRepository: GroupBuyRepository,
    private val userRepository: UserRepository,
    private val participationRepository: ParticipationRepository,
    private val favoriteRepository: FavoriteRepository,
    private val notifications: GroupBuyNotificationService,
) {
    fun getList(category: Category?, status: GroupBuyStatus?, cursor: Long?): GroupBuyListResponse {
        val found = groupBuyRepository.findPage(category, status, cursor, PageRequest.of(0, PAGE_SIZE + 1))
        val page = found.take(PAGE_SIZE)
        return GroupBuyListResponse(
            items = page.map(GroupBuySummaryResponse::from),
            nextCursor = if (found.size > PAGE_SIZE) page.last().id else null,
        )
    }

    fun getDetail(userId: Long, groupBuyId: Long): GroupBuyDetailResponse =
        GroupBuyDetailResponse.of(
            groupBuy = groupBuyRepository.getGroupBuy(groupBuyId),
            participantCount = participationRepository.countByGroupBuyId(groupBuyId).toInt(),
            joined = participationRepository.existsByUserIdAndGroupBuyId(userId, groupBuyId),
            favorited = favoriteRepository.existsByUserIdAndGroupBuyId(userId, groupBuyId),
        )

    fun previewPrice(userId: Long, request: PricePreviewRequest): PricePreviewResponse {
        val groupBuy = groupBuyRepository.getGroupBuy(request.groupBuyId)
        groupBuy.validateJoinable()
        val itemsAmount = request.items.sumOf { item ->
            groupBuy.findOrderableOption(item.optionId).price.toLong() * item.quantity
        }
        val count = participationRepository.countByGroupBuyId(groupBuy.id).toInt()
        val joined = participationRepository.existsByUserIdAndGroupBuyId(userId, groupBuy.id)
        val shippingShare = groupBuy.expectedShippingShare(count, joined)
        val maxShippingShare = groupBuy.maxShippingShare(count)
        return PricePreviewResponse(
            itemsAmount = itemsAmount,
            shippingShare = shippingShare,
            expectedAmount = itemsAmount + shippingShare,
            maxShippingShare = maxShippingShare,
            maxAmount = itemsAmount + maxShippingShare,
        )
    }

    @Transactional
    fun create(userId: Long, request: CreateGroupBuyRequest): CreateGroupBuyResponse {
        val owner = userRepository.findByIdOrNull(userId) ?: throw UserNotFoundException()
        val groupBuy = GroupBuy(
            owner = owner,
            title = request.title,
            category = request.category,
            description = request.description,
            shippingFee = request.shippingFee,
            deadline = request.deadline,
        )
        request.options.forEach { groupBuy.addOption(it.name, it.price) }
        val saved = groupBuyRepository.save(groupBuy)
        notifications.onCreated(saved)
        return CreateGroupBuyResponse(saved.id)
    }

    @Transactional
    fun update(userId: Long, groupBuyId: Long, request: UpdateGroupBuyRequest) {
        groupBuyRepository.getOwnedGroupBuyForUpdate(groupBuyId, userId).update(
            title = request.title,
            category = request.category,
            description = request.description,
            shippingFee = request.shippingFee,
            deadline = request.deadline,
            hasParticipants = participationRepository.countByGroupBuyId(groupBuyId) > 0,
        )
    }

    @Transactional
    fun changeStatus(userId: Long, groupBuyId: Long, request: ChangeStatusRequest) {
        val groupBuy = groupBuyRepository.getOwnedGroupBuyForUpdate(groupBuyId, userId)
        if (request.status == GroupBuyStatus.PAYMENT_COMPLETED || request.status == GroupBuyStatus.COMPLETED) {
            throw InvalidGroupBuyStatusChangeException()
        }
        if (request.status == GroupBuyStatus.CANCELED && groupBuy.status.canChangeTo(GroupBuyStatus.CANCELED) &&
            participationRepository.hasPaymentWithStatus(groupBuyId, PaymentStatus.REPORTED)
        ) {
            throw GroupBuyNotCancelableException()
        }
        groupBuy.changeStatus(request.status)
        if (request.status == GroupBuyStatus.CANCELED) notifications.onCanceled(groupBuyId)
    }

    @Transactional
    fun closeExpired(now: LocalDateTime = LocalDateTime.now()): Int =
        groupBuyRepository.closeExpired(now)

    @Transactional
    fun changeSoldOut(userId: Long, groupBuyId: Long, optionId: Long, request: ChangeSoldOutRequest) {
        groupBuyRepository.getOwnedGroupBuyForUpdate(groupBuyId, userId).findOption(optionId).soldOut = request.soldOut
    }
}
