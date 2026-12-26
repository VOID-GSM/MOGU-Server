package org.example.mogu.domain.auth.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.LocalDateTime

@Entity
@Table(name = "login_state")
class LoginState(
    @Id
    @Column(length = 64)
    val state: String,

    @Column(nullable = false, length = 128)
    val codeVerifier: String,

    @Column(nullable = false)
    val redirectUri: String,

    @Column(nullable = false, length = 64)
    val nonceHash: String,

    @Column(nullable = false)
    val expiresAt: LocalDateTime,
)
