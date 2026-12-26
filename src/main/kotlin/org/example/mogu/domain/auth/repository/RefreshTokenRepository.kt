package org.example.mogu.domain.auth.repository

import org.example.mogu.domain.auth.entity.RefreshToken
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.time.LocalDateTime

interface RefreshTokenRepository : JpaRepository<RefreshToken, Long> {
    fun findByTokenHash(tokenHash: String): RefreshToken?

    @Modifying
    @Query("delete from RefreshToken t where t.id = :id")
    fun deleteByIdReturningCount(@Param("id") id: Long): Int

    @Modifying
    @Query("delete from RefreshToken t where t.userId = :userId and t.tokenHash = :tokenHash")
    fun deleteByUserIdAndTokenHash(@Param("userId") userId: Long, @Param("tokenHash") tokenHash: String): Int

    @Modifying
    @Query("delete from RefreshToken t where t.expiresAt <= :now")
    fun deleteExpired(@Param("now") now: LocalDateTime): Int
}
