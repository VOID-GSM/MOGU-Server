package org.example.mogu.domain.auth.repository

import org.example.mogu.domain.auth.entity.LoginState
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.time.LocalDateTime

interface LoginStateRepository : JpaRepository<LoginState, String> {
    @Modifying
    @Query("delete from LoginState s where s.state = :state and s.expiresAt > :now")
    fun consume(@Param("state") state: String, @Param("now") now: LocalDateTime): Int

    @Modifying
    @Query("delete from LoginState s where s.expiresAt <= :now")
    fun deleteExpired(@Param("now") now: LocalDateTime): Int
}
