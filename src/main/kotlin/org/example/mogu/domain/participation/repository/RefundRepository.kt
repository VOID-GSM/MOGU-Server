package org.example.mogu.domain.participation.repository

import org.example.mogu.domain.participation.entity.Refund
import org.springframework.data.jpa.repository.JpaRepository

interface RefundRepository : JpaRepository<Refund, Long> {
    fun existsByPaymentId(paymentId: Long): Boolean
}
