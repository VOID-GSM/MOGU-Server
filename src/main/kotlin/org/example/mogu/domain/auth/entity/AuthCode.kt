package org.example.mogu.domain.auth.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.LocalDateTime

@Entity
@Table(name = "auth_code")
class AuthCode(
    @Id
    @Column(length = 64)
    val codeHash: String,

    @Column(nullable = false)
    val userId: Long,

    @Column(nullable = false, length = 64)
    val nonceHash: String,

    @Column(nullable = false)
    val isNewUser: Boolean,

    @Column(nullable = false)
    val expiresAt: LocalDateTime,
)
