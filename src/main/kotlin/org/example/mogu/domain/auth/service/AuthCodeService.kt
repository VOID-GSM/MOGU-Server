package org.example.mogu.domain.auth.service

import org.example.mogu.domain.auth.dto.response.SignedInUser
import org.example.mogu.domain.auth.entity.AuthCode
import org.example.mogu.domain.auth.exception.InvalidAuthCodeException
import org.example.mogu.domain.auth.repository.AuthCodeRepository
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.security.MessageDigest
import java.time.Duration
import java.time.LocalDateTime

private val AUTH_CODE_TTL: Duration = Duration.ofMinutes(1)

@Service
class AuthCodeService(private val authCodeRepository: AuthCodeRepository) {
    @Transactional
    fun create(user: SignedInUser, nonceHash: String, now: LocalDateTime = LocalDateTime.now()): String {
        val code = SecureTokens.random()
        authCodeRepository.save(
            AuthCode(SecureTokens.sha256(code), user.userId, nonceHash, user.isNewUser, now.plus(AUTH_CODE_TTL)),
        )
        return code
    }

    @Transactional(noRollbackFor = [InvalidAuthCodeException::class])
    fun consume(code: String, nonce: String, now: LocalDateTime = LocalDateTime.now()): SignedInUser {
        val codeHash = SecureTokens.sha256(code)
        val saved = authCodeRepository.findByIdOrNull(codeHash) ?: throw InvalidAuthCodeException()
        if (authCodeRepository.consume(codeHash, now) != 1) throw InvalidAuthCodeException()
        if (!MessageDigest.isEqual(saved.nonceHash.toByteArray(), SecureTokens.sha256(nonce).toByteArray())) {
            throw InvalidAuthCodeException()
        }
        return SignedInUser(saved.userId, saved.isNewUser)
    }

    @Transactional
    fun deleteExpired(now: LocalDateTime = LocalDateTime.now()): Int = authCodeRepository.deleteExpired(now)
}
