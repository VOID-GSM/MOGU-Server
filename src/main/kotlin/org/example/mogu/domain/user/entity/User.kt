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
import org.example.mogu.domain.notification.entity.NotificationType
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import java.time.LocalDateTime

@Entity
@Table(name = "users")
class User(
    @Column(nullable = false, unique = true)
    val email: String,

    @Column(nullable = false)
    var name: String,

    var grade: Int? = null,

    var classNum: Int? = null,

    var number: Int? = null,

    var studentNumber: Int? = null,

    var termsAgreedAt: LocalDateTime? = null,

    var privacyAgreedAt: LocalDateTime? = null,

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

    @ElementCollection
    @CollectionTable(name = "notification_disabled_type", joinColumns = [JoinColumn(name = "user_id")])
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "type", length = 40, nullable = false)
    val disabledNotificationTypes: MutableSet<NotificationType> = mutableSetOf(),
) {
    fun updateProfile(name: String, grade: Int?, classNum: Int?, number: Int?, studentNumber: Int?) {
        this.name = name
        this.grade = grade
        this.classNum = classNum
        this.number = number
        this.studentNumber = studentNumber
    }

    val termsAgreed: Boolean get() = termsAgreedAt != null && privacyAgreedAt != null

    fun agreeTerms(now: LocalDateTime = LocalDateTime.now()) {
        if (termsAgreedAt == null) termsAgreedAt = now
        if (privacyAgreedAt == null) privacyAgreedAt = now
    }

    fun updateNotificationSettings(
        pushEnabled: Boolean?,
        categories: Set<Category>?,
        typeEnabled: Map<NotificationType, Boolean>?,
    ) {
        pushEnabled?.let { this.pushEnabled = it }
        categories?.let {
            subscribedCategories.clear()
            subscribedCategories.addAll(it)
        }
        typeEnabled?.forEach { (type, enabled) ->
            if (enabled) disabledNotificationTypes.remove(type) else disabledNotificationTypes.add(type)
        }
    }
}
