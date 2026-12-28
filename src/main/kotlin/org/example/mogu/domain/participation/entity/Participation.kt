package org.example.mogu.domain.participation.entity

import jakarta.persistence.CascadeType
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.OneToMany
import jakarta.persistence.OrderBy
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint
import org.example.mogu.domain.groupbuy.entity.GroupBuy
import org.example.mogu.domain.groupbuy.entity.GroupBuyOption
import org.example.mogu.domain.groupbuy.entity.GroupBuyStatus
import org.example.mogu.domain.groupbuy.entity.PickupSlot
import org.example.mogu.domain.participation.exception.PaymentNotFoundException
import org.example.mogu.domain.participation.exception.PickupSlotNotSelectableException
import org.example.mogu.domain.user.entity.User

@Entity
@Table(name = "participation",
    uniqueConstraints = [UniqueConstraint(columnNames = ["user_id", "group_buy_id"])])
class Participation(
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    val user: User,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "group_buy_id", nullable = false)
    val groupBuy: GroupBuy,

    var finalAmount: Long? = null,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pickup_slot_id")
    var pickupSlot: PickupSlot? = null,

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0,
) {
    @Column(nullable = false)
    var pickedUp: Boolean = false

    @OneToMany(mappedBy = "participation", cascade = [CascadeType.ALL], orphanRemoval = true)
    val items: MutableList<ParticipationItem> = mutableListOf()

    @OneToMany(mappedBy = "participation", cascade = [CascadeType.ALL], orphanRemoval = true)
    @OrderBy("id")
    val payments: MutableList<Payment> = mutableListOf()

    fun addItem(option: GroupBuyOption, quantity: Int) {
        items.add(ParticipationItem(this, option, quantity))
    }

    fun replaceItems(newItems: List<Pair<GroupBuyOption, Int>>) {
        items.clear()
        newItems.forEach { (option, quantity) -> addItem(option, quantity) }
    }

    fun itemsAmount(): Long = items.sumOf { it.option.price.toLong() * it.quantity }

    fun settle(shippingShare: Int): Long = (itemsAmount() + shippingShare).also {
        finalAmount = it
        payments.add(Payment(this, it))
    }

    fun findPayment(paymentId: Long): Payment =
        payments.find { it.id == paymentId } ?: throw PaymentNotFoundException()

    fun selectPickupSlot(slot: PickupSlot) {
        if (groupBuy.status == GroupBuyStatus.COMPLETED || groupBuy.status == GroupBuyStatus.CANCELED) {
            throw PickupSlotNotSelectableException()
        }
        pickupSlot = slot
    }
}
