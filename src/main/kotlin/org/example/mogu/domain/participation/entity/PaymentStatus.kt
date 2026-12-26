package org.example.mogu.domain.participation.entity

enum class PaymentStatus {
    PENDING, REPORTED, CONFIRMED, REJECTED;

    fun canChangeTo(next: PaymentStatus): Boolean = when (this) {
        PENDING, REJECTED -> next == REPORTED
        REPORTED -> next == CONFIRMED || next == REJECTED
        CONFIRMED -> false
    }

    companion object {
        val TRANSFERRED = setOf(REPORTED, CONFIRMED)
    }
}
