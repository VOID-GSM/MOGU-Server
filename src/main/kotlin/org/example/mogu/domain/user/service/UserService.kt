package org.example.mogu.domain.user.service

import org.example.mogu.domain.groupbuy.dto.response.GroupBuySummaryResponse
import org.example.mogu.domain.groupbuy.repository.FavoriteRepository
import org.example.mogu.domain.groupbuy.repository.GroupBuyRepository
import org.example.mogu.domain.participation.repository.ParticipationRepository
import org.example.mogu.domain.user.dto.request.RegisterPushTokenRequest
import org.example.mogu.domain.user.dto.request.UpdateNotificationSettingsRequest
import org.example.mogu.domain.user.dto.response.NotificationSettingsResponse
import org.example.mogu.domain.user.dto.response.UserResponse
import org.example.mogu.domain.user.entity.PushToken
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
        val user = findUser(userId)
        user.updateNotificationSettings(request.pushEnabled, request.subscribedCategories)
        return NotificationSettingsResponse.from(user)
    }

    @Transactional
    fun registerPushToken(userId: Long, request: RegisterPushTokenRequest) {
        val user = findUser(userId)
        val pushToken = pushTokenRepository.findByToken(request.token)
        if (pushToken == null) {
            pushTokenRepository.save(PushToken(request.token, user))
        } else {
            pushToken.user = user
        }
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