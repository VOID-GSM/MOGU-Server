package org.example.mogu.domain.user.repository

import org.example.mogu.domain.user.entity.PushToken
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface PushTokenRepository : JpaRepository<PushToken, Long> {
    fun findByToken(token: String): PushToken?

    @Modifying
    @Query(
        value = "INSERT INTO push_token (token, user_id) VALUES (:token, :userId) AS new " +
                "ON DUPLICATE KEY UPDATE user_id = new.user_id",
        nativeQuery = true,
    )
    fun upsert(@Param("token") token: String, @Param("userId") userId: Long)
}
