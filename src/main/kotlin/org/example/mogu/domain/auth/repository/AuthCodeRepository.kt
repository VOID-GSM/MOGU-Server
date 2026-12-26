package org.example.mogu.domain.auth.repository

import org.example.mogu.domain.auth.entity.AuthCode
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.time.LocalDateTime

interface AuthCodeRepository : JpaRepository<AuthCode, String> {
    @Modifying
    @Query("delete from AuthCode c where c.codeHash = :codeHash and c.expiresAt > :now")
    fun consume(@Param("codeHash") codeHash: String, @Param("now") now: LocalDateTime): Int

    @Modifying
    @Query("delete from AuthCode c where c.expiresAt <= :now")
    fun deleteExpired(@Param("now") now: LocalDateTime): Int
}
