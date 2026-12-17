package org.example.mogu.domain.participation.entity

import jakarta.persistence.CascadeType
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.OneToMany
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint
import org.example.mogu.domain.groupbuy.entity.GroupBuy
import org.example.mogu.domain.groupbuy.entity.GroupBuyOption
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

    var finalAmount: Int? = null,

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0,
) {
    @OneToMany(mappedBy = "participation", cascade = [CascadeType.ALL], orphanRemoval = true)
    val items: MutableList<ParticipationItem> = mutableListOf()

    fun addItem(option: GroupBuyOption, quantity: Int) {
        items.add(ParticipationItem(this, option, quantity))
    }

    fun itemsAmount(): Int = items.sumOf { it.option.price * it.quantity }

    fun settle(shippingShare: Int): Int = (itemsAmount() + shippingShare).also { finalAmount = it }
}