package org.example.mogu.domain.user.service

import org.example.mogu.domain.groupbuy.dto.response.GroupBuySummaryResponse
import org.example.mogu.domain.groupbuy.repository.FavoriteRepository
import org.example.mogu.domain.groupbuy.repository.GroupBuyRepository
import org.example.mogu.domain.notification.exception.MandatoryNotificationException
import org.example.mogu.domain.participation.repository.ParticipationRepository
import org.example.mogu.domain.user.dto.request.RegisterPushTokenRequest
import org.example.mogu.domain.user.dto.request.UpdateNotificationSettingsRequest
import org.example.mogu.domain.user.dto.response.NotificationSettingsResponse
import org.example.mogu.domain.user.dto.response.UserResponse
import org.example.mogu.domain.user.entity.User
import org.example.mogu.domain.user.exception.UserNotFoundException
import org.example.mogu.domain.user.repository.PushTokenRepository
import org.example.mogu.domain.user.repository.UserRepository
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
@Transactional(readOnly = true)
class UserService(
    private val userRepository: UserRepository,
    private val pushTokenRepository: PushTokenRepository,
    private val participationRepository: ParticipationRepository,
    private val groupBuyRepository: GroupBuyRepository,
    private val favoriteRepository: FavoriteRepository,
) {
    fun getMe(userId: Long): UserResponse = UserResponse.from(findUser(userId))

    fun getNotificationSettings(userId: Long): NotificationSettingsResponse =
        NotificationSettingsResponse.from(findUser(userId))

    @Transactional
    fun updateNotificationSettings(userId: Long, request: UpdateNotificationSettingsRequest): NotificationSettingsResponse {
        if (request.typeEnabled?.any { (type, enabled) -> type.mandatory && !enabled } == true) {
            throw MandatoryNotificationException()
        }
        val user = userRepository.findByIdForNotificationSettings(userId) ?: throw UserNotFoundException()
        user.updateNotificationSettings(request.pushEnabled, request.subscribedCategories, request.typeEnabled)
        return NotificationSettingsResponse.from(user)
    }

    @Transactional
    fun agreeTerms(userId: Long) {
        findUser(userId).agreeTerms()
    }

    @Transactional
    fun registerPushToken(userId: Long, request: RegisterPushTokenRequest) {
        if (!userRepository.existsById(userId)) throw UserNotFoundException()
        pushTokenRepository.upsert(request.token, userId)
    }

    fun getMyParticipations(userId: Long): List<GroupBuySummaryResponse> =
        participationRepository.findAllByUserIdOrderByIdDesc(userId).map { GroupBuySummaryResponse.from(it.groupBuy) }

    fun getMyGroupBuys(userId: Long): List<GroupBuySummaryResponse> =
        groupBuyRepository.findAllByOwnerIdOrderByIdDesc(userId).map(GroupBuySummaryResponse::from)

    fun getMyFavorites(userId: Long): List<GroupBuySummaryResponse> =
        favoriteRepository.findAllByUserIdOrderByIdDesc(userId).map { GroupBuySummaryResponse.from(it.groupBuy) }

    private fun findUser(userId: Long): User =
        userRepository.findByIdOrNull(userId) ?: throw UserNotFoundException()
}
