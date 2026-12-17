package org.example.mogu.domain.user.entity

import jakarta.persistence.CollectionTable
import jakarta.persistence.Column
import jakarta.persistence.ElementCollection
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.Table
import org.example.mogu.domain.groupbuy.entity.Category

@Entity
@Table(name = "users")
class User(
    @Column(nullable = false, unique = true)
    val email: String,

    @Column(nullable = false)
    var name: String,

    @Column(nullable = false)
    var pushEnabled: Boolean = true,

    @ElementCollection
    @CollectionTable(name = "user_subscribed_category", joinColumns = [JoinColumn(name = "user_id")])
    @Enumerated(EnumType.STRING)
    @Column(name = "category")
    val subscribedCategories: MutableSet<Category> = mutableSetOf(),

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0,
) {
    fun updateNotificationSettings(pushEnabled: Boolean?, categories: Set<Category>?) {
        pushEnabled?.let { this.pushEnabled = it }
        categories?.let {
            subscribedCategories.clear()
            subscribedCategories.addAll(it)
        }
    }
}