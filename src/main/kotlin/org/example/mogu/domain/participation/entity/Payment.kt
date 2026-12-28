package org.example.mogu.domain.participation.entity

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
import jakarta.persistence.Table
import org.example.mogu.domain.participation.exception.InvalidPaymentStatusChangeException
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

@Entity
@Table(name = "payment")
class Payment(
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "participation_id", nullable = false)
    val participation: Participation,

    @Column(nullable = false)
    val amount: Long,

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    var status: PaymentStatus = PaymentStatus.PENDING,

    var reportedAt: LocalDateTime? = null,

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0,
) {
    fun report(now: LocalDateTime = LocalDateTime.now()) {
        changeStatus(PaymentStatus.REPORTED)
        val latest = now.truncatedTo(ChronoUnit.MICROS)
        reportedAt = reportedAt?.let { maxOf(latest, it.plusNanos(1_000)) } ?: latest
    }

    fun confirm() = changeStatus(PaymentStatus.CONFIRMED)

    fun reject() = changeStatus(PaymentStatus.REJECTED)

    private fun changeStatus(next: PaymentStatus) {
        if (!status.canChangeTo(next)) throw InvalidPaymentStatusChangeException()
        status = next
    }
}
