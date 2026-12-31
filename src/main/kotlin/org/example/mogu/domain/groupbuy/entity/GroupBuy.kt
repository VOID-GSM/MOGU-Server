package org.example.mogu.domain.groupbuy.entity

import jakarta.persistence.CascadeType
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.OneToMany
import jakarta.persistence.OrderBy
import jakarta.persistence.Table
import org.example.mogu.domain.groupbuy.exception.FinalShippingFeeExceededException
import org.example.mogu.domain.groupbuy.exception.GroupBuyCanceledException
import org.example.mogu.domain.groupbuy.exception.GroupBuyNotJoinableException
import org.example.mogu.domain.groupbuy.exception.GroupBuyNotRecruitingException
import org.example.mogu.domain.groupbuy.exception.GroupBuyNotSettleableException
import org.example.mogu.domain.groupbuy.exception.GroupBuyNotSettledException
import org.example.mogu.domain.groupbuy.exception.GroupBuyOptionNotFoundException
import org.example.mogu.domain.groupbuy.exception.InvalidGroupBuyStatusChangeException
import org.example.mogu.domain.groupbuy.exception.NotGroupBuyOwnerException
import org.example.mogu.domain.groupbuy.exception.ShippingFeeIncreaseNotAllowedException
import org.example.mogu.domain.groupbuy.exception.SoldOutOptionException
import org.example.mogu.domain.user.entity.User
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import java.time.LocalDateTime

@Entity
@Table(name = "group_buy")
class GroupBuy(
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_id", nullable = false)
    val owner: User,

    @Column(nullable = false)
    var title: String,

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    var category: Category,

    @Column(nullable = false, length = 2000)
    var description: String,

    @Column(nullable = false)
    var shippingFee: Int,

    @JdbcTypeCode(SqlTypes.LOCAL_DATE_TIME)
    @Column(nullable = false)
    var deadline: LocalDateTime,

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    var status: GroupBuyStatus = GroupBuyStatus.RECRUITING,

    var finalShippingFee: Int? = null,

    @Column(nullable = false, updatable = false)
    val createdAt: LocalDateTime = LocalDateTime.now(),

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0,
) {
    @OneToMany(mappedBy = "groupBuy", cascade = [CascadeType.ALL], orphanRemoval = true)
    @OrderBy("id")
    val options: MutableList<GroupBuyOption> = mutableListOf()

    fun addOption(name: String, price: Int) {
        options.add(GroupBuyOption(this, name, price))
    }

    fun findOption(optionId: Long): GroupBuyOption =
        options.find { it.id == optionId } ?: throw GroupBuyOptionNotFoundException()

    fun findOrderableOption(optionId: Long): GroupBuyOption =
        findOption(optionId).also { if (it.soldOut) throw SoldOutOptionException() }

    fun validateJoinable(now: LocalDateTime = LocalDateTime.now()) {
        if (status != GroupBuyStatus.RECRUITING || !deadline.isAfter(now)) throw GroupBuyNotJoinableException()
    }

    fun validateNotCanceled() {
        if (status == GroupBuyStatus.CANCELED) throw GroupBuyCanceledException()
    }

    fun validateOwner(userId: Long) {
        if (owner.id != userId) throw NotGroupBuyOwnerException()
    }

    fun update(
        title: String?,
        category: Category?,
        description: String?,
        shippingFee: Int?,
        deadline: LocalDateTime?,
        hasParticipants: Boolean,
    ) {
        if (status != GroupBuyStatus.RECRUITING) throw GroupBuyNotRecruitingException()
        if (hasParticipants && shippingFee != null && shippingFee > this.shippingFee) {
            throw ShippingFeeIncreaseNotAllowedException()
        }
        title?.let { this.title = it }
        category?.let { this.category = it }
        description?.let { this.description = it }
        shippingFee?.let { this.shippingFee = it }
        deadline?.let { this.deadline = it }
    }

    fun changeStatus(next: GroupBuyStatus) {
        if (!status.canChangeTo(next)) throw InvalidGroupBuyStatusChangeException()
        if (next in setOf(GroupBuyStatus.PAYMENT_COMPLETED, GroupBuyStatus.COMPLETED) && finalShippingFee == null) {
            throw GroupBuyNotSettledException()
        }
        status = next
    }

    fun settle(finalShippingFee: Int) {
        if (status != GroupBuyStatus.CLOSED || this.finalShippingFee != null) throw GroupBuyNotSettleableException()
        if (finalShippingFee > shippingFee) throw FinalShippingFeeExceededException()
        this.finalShippingFee = finalShippingFee
    }

    fun shippingShare(participantCount: Int): Int =
        Math.ceilDiv(finalShippingFee ?: shippingFee, maxOf(participantCount, 1))

    fun expectedShippingShare(participantCount: Int, joined: Boolean): Int =
        shippingShare(if (joined) participantCount else participantCount + 1)

    fun maxShippingShare(participantCount: Int): Int =
        if (finalShippingFee == null) shippingFee else shippingShare(participantCount)

    fun shippingShares(participantCount: Int): List<Int> {
        val fee = finalShippingFee ?: shippingFee
        val base = fee / maxOf(participantCount, 1)
        val remainder = fee % maxOf(participantCount, 1)
        return List(participantCount) { index -> if (index < remainder) base + 1 else base }
    }
}
