package org.example.mogu.domain.participation.service

import org.example.mogu.domain.groupbuy.entity.GroupBuy
import org.example.mogu.domain.groupbuy.entity.GroupBuyStatus
import org.example.mogu.domain.groupbuy.repository.GroupBuyRepository
import org.example.mogu.domain.groupbuy.repository.getOwnedGroupBuy
import org.example.mogu.domain.groupbuy.repository.getOwnedGroupBuyForUpdate
import org.example.mogu.domain.notification.entity.NotificationType
import org.example.mogu.domain.notification.service.NotificationPublisher
import org.example.mogu.domain.participation.dto.response.OwnerParticipationListResponse
import org.example.mogu.domain.participation.dto.response.OwnerParticipationResponse
import org.example.mogu.domain.participation.dto.response.OwnerPaymentResponse
import org.example.mogu.domain.participation.dto.response.OwnerPickupSlotResponse
import org.example.mogu.domain.participation.dto.response.ParticipantResponse
import org.example.mogu.domain.participation.dto.response.ParticipationItemResponse
import org.example.mogu.domain.participation.dto.response.PaymentDecisionResponse
import org.example.mogu.domain.participation.dto.response.PickupStatusResponse
import org.example.mogu.domain.participation.dto.response.RefundResponse
import org.example.mogu.domain.participation.entity.Participation
import org.example.mogu.domain.participation.entity.PaymentStatus
import org.example.mogu.domain.participation.entity.Refund
import org.example.mogu.domain.participation.exception.AlreadyRefundedException
import org.example.mogu.domain.participation.exception.InvalidPaymentStatusChangeException
import org.example.mogu.domain.participation.exception.ParticipationNotCancelableException
import org.example.mogu.domain.participation.exception.ParticipationNotFoundException
import org.example.mogu.domain.participation.exception.PaymentNotRefundableException
import org.example.mogu.domain.participation.exception.PickupStatusNotChangeableException
import org.example.mogu.domain.participation.repository.ParticipationRepository
import org.example.mogu.domain.participation.repository.RefundRepository
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

@Service
@Transactional(readOnly = true)
class OwnerParticipationService(
    private val groupBuyRepository: GroupBuyRepository,
    private val participationRepository: ParticipationRepository,
    private val refundRepository: RefundRepository,
    private val notifications: NotificationPublisher,
    private val clock: Clock,
) {
    fun getList(
        ownerId: Long,
        groupBuyId: Long,
        paymentStatus: PaymentStatus?,
        pickedUp: Boolean?,
        cursor: Long?,
        size: Int,
    ): OwnerParticipationListResponse {
        groupBuyRepository.getOwnedGroupBuy(groupBuyId, ownerId)
        val found = participationRepository.findOwnerPageIds(
            groupBuyId, cursor, pickedUp, paymentStatus, PageRequest.of(0, size + 1),
        )
        val ids = found.take(size)
        if (ids.isEmpty()) return OwnerParticipationListResponse(emptyList(), null)

        val payments = participationRepository.findLatestPayments(ids).associateBy { it.participation.id }
        val items = participationRepository.findAllByIdInOrderByIdDesc(ids).map { participation ->
            OwnerParticipationResponse(
                id = participation.id,
                participant = ParticipantResponse(participation.user.id, participation.user.name),
                items = participation.items.map(ParticipationItemResponse::from).sortedBy { it.optionId },
                finalAmount = participation.finalAmount,
                payment = payments[participation.id]?.let { OwnerPaymentResponse(it.id, it.amount, it.status) },
                pickupSlot = participation.pickupSlot?.let {
                    OwnerPickupSlotResponse(
                        it.id, it.startAt.atZone(clock.zone).toInstant(), it.endAt.atZone(clock.zone).toInstant(), it.location,
                    )
                },
                pickedUp = participation.pickedUp,
            )
        }
        return OwnerParticipationListResponse(items, if (found.size > size) ids.last() else null)
    }

    @Transactional
    fun decidePayment(
        ownerId: Long,
        groupBuyId: Long,
        participationId: Long,
        paymentId: Long,
        status: PaymentStatus,
    ): PaymentDecisionResponse {
        val groupBuy = groupBuyRepository.getOwnedGroupBuyForUpdate(groupBuyId, ownerId)
        val participation = getParticipation(groupBuyId, participationId)
        val payment = participation.findPayment(paymentId)
        groupBuy.validateNotCanceled()

        val (type, message) = when (status) {
            PaymentStatus.CONFIRMED -> {
                payment.confirm()
                advanceIfAllPaid(groupBuy)
                NotificationType.PAYMENT_CONFIRMED to "공구 입금이 확인되었습니다."
            }
            PaymentStatus.REJECTED -> {
                payment.reject()
                NotificationType.PAYMENT_REJECTED to "공구 입금 신고가 반려되었습니다."
            }
            else -> throw InvalidPaymentStatusChangeException()
        }
        val occurrence = "${payment.id}:${payment.reportedAt}"
        notifications.publish(groupBuyId, type, listOf(participation.user.id), message, occurrence)
        return PaymentDecisionResponse(payment.id, payment.status, groupBuy.status)
    }

    @Transactional
    fun cancel(ownerId: Long, groupBuyId: Long, participationId: Long) {
        val groupBuy = groupBuyRepository.getOwnedGroupBuyForUpdate(groupBuyId, ownerId)
        val participation = getParticipation(groupBuyId, participationId)
        groupBuy.validateNotCanceled()
        if (groupBuy.finalShippingFee != null || participation.payments.isNotEmpty()) {
            throw ParticipationNotCancelableException()
        }
        participationRepository.delete(participation)
    }

    @Transactional
    fun recordRefund(ownerId: Long, groupBuyId: Long, participationId: Long, paymentId: Long): RefundResponse {
        val groupBuy = groupBuyRepository.getOwnedGroupBuyForUpdate(groupBuyId, ownerId)
        val payment = getParticipation(groupBuyId, participationId).findPayment(paymentId)
        if (groupBuy.status != GroupBuyStatus.CANCELED || payment.status != PaymentStatus.CONFIRMED) {
            throw PaymentNotRefundableException()
        }
        if (refundRepository.existsByPaymentId(payment.id)) throw AlreadyRefundedException()

        val now = LocalDateTime.now(clock).truncatedTo(ChronoUnit.MICROS)
        val refund = refundRepository.save(Refund(payment, now))
        return RefundResponse(refund.id, payment.id, refund.amount, refund.recordedAt.atZone(clock.zone).toInstant())
    }

    @Transactional
    fun changePickupStatus(ownerId: Long, groupBuyId: Long, participationId: Long, pickedUp: Boolean): PickupStatusResponse {
        val groupBuy = groupBuyRepository.getOwnedGroupBuyForUpdate(groupBuyId, ownerId)
        val participation = getParticipation(groupBuyId, participationId)
        groupBuy.validateNotCanceled()
        if (groupBuy.status != GroupBuyStatus.ORDER_COMPLETED) {
            if (groupBuy.status == GroupBuyStatus.COMPLETED && participation.pickedUp == pickedUp) {
                return PickupStatusResponse(participation.id, pickedUp, groupBuy.status)
            }
            throw PickupStatusNotChangeableException()
        }

        participation.pickedUp = pickedUp
        if (pickedUp && !participationRepository.existsByGroupBuyIdAndPickedUpFalse(groupBuyId) &&
            participationRepository.countWithoutConfirmedPayment(groupBuyId) == 0L
        ) {
            groupBuy.changeStatus(GroupBuyStatus.COMPLETED)
        }
        return PickupStatusResponse(participation.id, pickedUp, groupBuy.status)
    }

    private fun getParticipation(groupBuyId: Long, id: Long): Participation =
        participationRepository.findByIdAndGroupBuyId(id, groupBuyId) ?: throw ParticipationNotFoundException()

    private fun advanceIfAllPaid(groupBuy: GroupBuy) {
        if (groupBuy.status == GroupBuyStatus.CLOSED && groupBuy.finalShippingFee != null &&
            participationRepository.countByGroupBuyId(groupBuy.id) > 0 &&
            participationRepository.countWithoutConfirmedPayment(groupBuy.id) == 0L
        ) {
            groupBuy.changeStatus(GroupBuyStatus.PAYMENT_COMPLETED)
        }
    }
}
