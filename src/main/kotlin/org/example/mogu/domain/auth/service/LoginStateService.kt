package org.example.mogu.domain.auth.service

import org.example.mogu.domain.auth.entity.LoginState
import org.example.mogu.domain.auth.exception.InvalidLoginStateException
import org.example.mogu.domain.auth.repository.LoginStateRepository
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Duration
import java.time.LocalDateTime

private val LOGIN_STATE_TTL: Duration = Duration.ofMinutes(10)

@Service
class LoginStateService(private val loginStateRepository: LoginStateRepository) {
    @Transactional
    fun create(
        state: String,
        codeVerifier: String,
        redirectUri: String,
        nonceHash: String,
        now: LocalDateTime = LocalDateTime.now(),
    ) {
        loginStateRepository.save(LoginState(state, codeVerifier, redirectUri, nonceHash, now.plus(LOGIN_STATE_TTL)))
    }

    @Transactional
    fun consume(state: String, now: LocalDateTime = LocalDateTime.now()): LoginState {
        val saved = loginStateRepository.findByIdOrNull(state) ?: throw InvalidLoginStateException()
        if (loginStateRepository.consume(state, now) != 1) throw InvalidLoginStateException()
        return saved
    }

    @Transactional
    fun deleteExpired(now: LocalDateTime = LocalDateTime.now()): Int = loginStateRepository.deleteExpired(now)
}
