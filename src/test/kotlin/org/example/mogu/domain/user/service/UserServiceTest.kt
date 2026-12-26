package org.example.mogu.domain.user.service

import jakarta.persistence.EntityManager
import org.example.mogu.domain.groupbuy.entity.Category
import org.example.mogu.domain.groupbuy.entity.GroupBuy
import org.example.mogu.domain.groupbuy.repository.GroupBuyRepository
import org.example.mogu.domain.participation.entity.Participation
import org.example.mogu.domain.participation.repository.ParticipationRepository
import org.example.mogu.domain.user.dto.request.RegisterPushTokenRequest
import org.example.mogu.domain.user.dto.request.UpdateNotificationSettingsRequest
import org.example.mogu.domain.user.entity.User
import org.example.mogu.domain.user.exception.UserNotFoundException
import org.example.mogu.domain.user.repository.PushTokenRepository
import org.example.mogu.domain.user.repository.UserRepository
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@SpringBootTest
@Transactional
class UserServiceTest @Autowired constructor(
    private val userService: UserService,
    private val userRepository: UserRepository,
    private val pushTokenRepository: PushTokenRepository,
    private val groupBuyRepository: GroupBuyRepository,
    private val participationRepository: ParticipationRepository,
    private val entityManager: EntityManager,
) {
    @Test
    fun `없는 회원을 조회하면 UserNotFoundException`() {
        assertFailsWith<UserNotFoundException> { userService.getMe(-1) }
    }

    @Test
    fun `약관에 동의하면 내 정보에 동의 여부가 나오고 다시 동의해도 처음 동의 시각을 유지한다`() {
        val user = userRepository.save(User(email = "terms@test.gsm.hs.kr", name = "terms"))
        assertFalse(userService.getMe(user.id).termsAgreed)

        userService.agreeTerms(user.id)
        val firstAgreedAt = user.termsAgreedAt
        userService.agreeTerms(user.id)

        assertTrue(userService.getMe(user.id).termsAgreed)
        assertEquals(firstAgreedAt, user.termsAgreedAt)
    }

    @Test
    fun `알림 설정에서 null인 필드는 기존 값을 유지한다`() {
        val user = saveUser("a", categories = setOf(Category.FOOD))

        userService.updateNotificationSettings(user.id, UpdateNotificationSettingsRequest(pushEnabled = false))
        clearContext()

        val settings = userService.getNotificationSettings(user.id)
        assertFalse(settings.pushEnabled)
        assertEquals(setOf(Category.FOOD), settings.subscribedCategories)
    }

    @Test
    fun `구독 카테고리에 빈 Set을 보내면 전부 해제된다`() {
        val user = saveUser("a", categories = setOf(Category.FOOD, Category.DAILY))

        userService.updateNotificationSettings(user.id, UpdateNotificationSettingsRequest(subscribedCategories = emptySet()))
        clearContext()

        assertEquals(emptySet<Category>(), userService.getNotificationSettings(user.id).subscribedCategories)
    }

    @Test
    fun `새 푸시 토큰을 등록한다`() {
        val user = saveUser("a")

        userService.registerPushToken(user.id, RegisterPushTokenRequest("token-1"))
        clearContext()

        assertEquals(user.id, pushTokenRepository.findByToken("token-1")?.user?.id)
    }

    @Test
    fun `다른 회원이 가진 토큰을 등록하면 소유자가 옮겨진다`() {
        val previousOwner = saveUser("a")
        val newOwner = saveUser("b")
        userService.registerPushToken(previousOwner.id, RegisterPushTokenRequest("token-1"))

        userService.registerPushToken(newOwner.id, RegisterPushTokenRequest("token-1"))
        clearContext()

        assertEquals(newOwner.id, pushTokenRepository.findByToken("token-1")?.user?.id)
        assertEquals(1, pushTokenRepository.findAll().count { it.token == "token-1" })
    }

    @Test
    fun `없는 회원으로 푸시 토큰을 등록하면 UserNotFoundException`() {
        assertFailsWith<UserNotFoundException> {
            userService.registerPushToken(-1, RegisterPushTokenRequest("token-1"))
        }
    }

    @Test
    fun `내가 참여한 공구는 최근 참여순으로 조회된다`() {
        val owner = saveUser("owner")
        val user = saveUser("a")
        val deadline = LocalDateTime.now().plusDays(1)
        val first = groupBuyRepository.save(GroupBuy(owner, "첫 공구", Category.FOOD, "설명", 0, deadline))
        val second = groupBuyRepository.save(GroupBuy(owner, "두번째 공구", Category.DAILY, "설명", 0, deadline))
        participationRepository.save(Participation(user, first))
        participationRepository.save(Participation(user, second))
        clearContext()

        val result = userService.getMyParticipations(user.id)

        assertEquals(listOf(second.id, first.id), result.map { it.id })
    }

    private fun saveUser(key: String, categories: Set<Category> = emptySet()): User =
        userRepository.save(User(email = "$key@test.gsm.hs.kr", name = key, subscribedCategories = categories.toMutableSet()))

    private fun clearContext() {
        entityManager.flush()
        entityManager.clear()
    }
}
