package org.example.mogu.domain.participation.repository

import org.example.mogu.domain.participation.entity.Participation
import org.example.mogu.domain.participation.entity.Payment
import org.example.mogu.domain.participation.entity.PaymentStatus
import org.example.mogu.domain.participation.exception.ParticipationNotFoundException
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.EntityGraph
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface ParticipationRepository : JpaRepository<Participation, Long> {
    @EntityGraph(attributePaths = ["groupBuy"])
    fun findAllByUserIdOrderByIdDesc(userId: Long): List<Participation>

    fun countByGroupBuyId(groupBuyId: Long): Long

    @Query("select count(p) > 0 from Payment p where p.participation.groupBuy.id = :groupBuyId and p.status = :status")
    fun hasPaymentWithStatus(
        @Param("groupBuyId") groupBuyId: Long,
        @Param("status") status: PaymentStatus,
    ): Boolean

    fun existsByUserIdAndGroupBuyId(userId: Long, groupBuyId: Long): Boolean

    @EntityGraph(attributePaths = ["user", "items", "items.option"])
    fun findAllByGroupBuyIdOrderById(groupBuyId: Long): List<Participation>

    @EntityGraph(attributePaths = ["items", "items.option", "pickupSlot"])
    fun findByUserIdAndGroupBuyId(userId: Long, groupBuyId: Long): Participation?

    fun findByIdAndGroupBuyId(id: Long, groupBuyId: Long): Participation?

    @Query(
        """
        select p.id from Participation p
        where p.groupBuy.id = :groupBuyId
          and (:cursor is null or p.id < :cursor)
          and (:pickedUp is null or p.pickedUp = :pickedUp)
          and (:paymentStatus is null or exists (
              select pay.id from Payment pay where pay.participation = p and pay.status = :paymentStatus
                and pay.id = (select max(latest.id) from Payment latest where latest.participation = p)
          ))
        order by p.id desc
        """,
    )
    fun findOwnerPageIds(
        groupBuyId: Long,
        cursor: Long?,
        pickedUp: Boolean?,
        paymentStatus: PaymentStatus?,
        pageable: Pageable,
    ): List<Long>

    @EntityGraph(attributePaths = ["user", "items", "items.option", "pickupSlot"])
    fun findAllByIdInOrderByIdDesc(ids: Collection<Long>): List<Participation>

    @Query(
        """
        select pay from Payment pay where pay.participation.id in :ids
          and pay.id = (select max(latest.id) from Payment latest where latest.participation = pay.participation)
        """,
    )
    fun findLatestPayments(ids: Collection<Long>): List<Payment>

    @Query(
        """
        select count(p) from Participation p where p.groupBuy.id = :groupBuyId
          and not exists (
              select pay.id from Payment pay where pay.participation = p
                and pay.status = org.example.mogu.domain.participation.entity.PaymentStatus.CONFIRMED
                and pay.id = (select max(latest.id) from Payment latest where latest.participation = p)
          )
        """,
    )
    fun countWithoutConfirmedPayment(groupBuyId: Long): Long

    fun existsByGroupBuyIdAndPickedUpFalse(groupBuyId: Long): Boolean
}

fun ParticipationRepository.getMyParticipation(userId: Long, groupBuyId: Long): Participation =
    findByUserIdAndGroupBuyId(userId, groupBuyId) ?: throw ParticipationNotFoundException()
