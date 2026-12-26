package org.example.mogu.domain.auth.service

import org.example.mogu.domain.auth.client.DataGsmUserInfo
import org.example.mogu.domain.auth.dto.response.SignedInUser
import org.example.mogu.domain.auth.dto.response.TokenResponse
import org.example.mogu.domain.auth.entity.RefreshToken
import org.example.mogu.domain.auth.exception.InvalidRefreshTokenException
import org.example.mogu.domain.auth.repository.RefreshTokenRepository
import org.example.mogu.domain.user.entity.User
import org.example.mogu.domain.user.repository.UserRepository
import org.example.mogu.global.security.AccessTokenIssuer
import org.example.mogu.global.security.JwtProperties
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime

@Service
class TokenService(
    private val userRepository: UserRepository,
    private val refreshTokenRepository: RefreshTokenRepository,
    private val accessTokenIssuer: AccessTokenIssuer,
    private val jwtProperties: JwtProperties,
) {
    @Transactional
    fun signIn(userInfo: DataGsmUserInfo): SignedInUser {
        val existing = userRepository.findByEmail(userInfo.email)
        val user = existing ?: User(email = userInfo.email, name = userInfo.displayName)
        val student = userInfo.student
        user.updateProfile(userInfo.displayName, student?.grade, student?.classNum, student?.number, student?.studentNumber)
        if (existing == null) userRepository.save(user)
        return SignedInUser(user.id, isNewUser = existing == null)
    }

    @Transactional
    fun refresh(refreshToken: String, now: LocalDateTime = LocalDateTime.now()): TokenResponse {
        val saved = refreshTokenRepository.findByTokenHash(SecureTokens.sha256(refreshToken))
            ?.takeIf { it.expiresAt.isAfter(now) }
            ?: throw InvalidRefreshTokenException()
        if (refreshTokenRepository.deleteByIdReturningCount(saved.id) != 1) throw InvalidRefreshTokenException()
        return issue(saved.userId, now)
    }

    @Transactional
    fun logout(userId: Long, refreshToken: String) {
        refreshTokenRepository.deleteByUserIdAndTokenHash(userId, SecureTokens.sha256(refreshToken))
    }

    @Transactional
    fun deleteExpired(now: LocalDateTime = LocalDateTime.now()): Int = refreshTokenRepository.deleteExpired(now)

    @Transactional
    fun issue(userId: Long, now: LocalDateTime = LocalDateTime.now()): TokenResponse {
        val refreshToken = SecureTokens.random()
        refreshTokenRepository.save(
            RefreshToken(userId, SecureTokens.sha256(refreshToken), now.plus(jwtProperties.refreshTokenTtl)),
        )
        return TokenResponse(
            accessToken = accessTokenIssuer.issue(userId),
            refreshToken = refreshToken,
            accessTokenExpiresIn = jwtProperties.accessTokenTtl.toSeconds(),
        )
    }
}
