package org.example.mogu.domain.user.repository

import org.example.mogu.domain.user.entity.PushToken
import org.springframework.data.jpa.repository.JpaRepository

interface PushTokenRepository : JpaRepository<PushToken, Long> {
    fun findByToken(token: String): PushToken?
}