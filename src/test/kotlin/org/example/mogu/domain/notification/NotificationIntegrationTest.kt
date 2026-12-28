package org.example.mogu.domain.notification

import jakarta.persistence.EntityManager
import org.hamcrest.Matchers.nullValue
import org.example.mogu.domain.groupbuy.dto.request.ChangeStatusRequest
import org.example.mogu.domain.groupbuy.dto.request.CreateGroupBuyRequest
import org.example.mogu.domain.groupbuy.dto.request.OptionRequest
import org.example.mogu.domain.groupbuy.entity.Category
import org.example.mogu.domain.groupbuy.entity.GroupBuy
import org.example.mogu.domain.groupbuy.entity.GroupBuyStatus
import org.example.mogu.domain.groupbuy.repository.GroupBuyRepository
import org.example.mogu.domain.groupbuy.service.FavoriteService
import org.example.mogu.domain.groupbuy.service.GroupBuyService
import org.example.mogu.domain.notification.config.NotificationProperties
import org.example.mogu.domain.notification.dto.response.NotificationResponse
import org.example.mogu.domain.notification.entity.NotificationDestination
import org.example.mogu.domain.notification.entity.NotificationType
import org.example.mogu.domain.notification.repository.NotificationAudienceRepository
import org.example.mogu.domain.notification.scheduler.NotificationScheduler
import org.example.mogu.domain.notification.service.NotificationBatchService
import org.example.mogu.domain.notification.service.NotificationPublisher
import org.example.mogu.domain.notification.service.NotificationService
import org.example.mogu.domain.participation.entity.Participation
import org.example.mogu.domain.participation.repository.ParticipationRepository
import org.example.mogu.domain.user.entity.User
import org.example.mogu.domain.user.repository.UserRepository
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.BDDMockito.given
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.http.MediaType
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.patch
import org.springframework.test.web.servlet.post
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.LocalDateTime
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class NotificationIntegrationTest @Autowired constructor(
    private val mvc: MockMvc,
    private val users: UserRepository,
    private val groupBuys: GroupBuyRepository,
    private val groupBuyService: GroupBuyService,
    private val participations: ParticipationRepository,
    private val favorites: FavoriteService,
    private val publisher: NotificationPublisher,
    private val notifications: NotificationService,
    private val batch: NotificationBatchService,
    private val audience: NotificationAudienceRepository,
    private val scheduler: NotificationScheduler,
    private val properties: NotificationProperties,
    private val entityManager: EntityManager,
    private val jdbc: JdbcClient,
) {
    private val fixedTime = LocalDateTime.of(2030, 1, 15, 12, 0)

    @MockitoBean(name = "notificationClock", enforceOverride = true)
    private lateinit var notificationClock: Clock

    @BeforeEach
    fun setUpClock() {
        given(notificationClock.zone).willReturn(ZoneOffset.UTC)
        setTime(fixedTime)
    }

    @Test
    fun `지원하는 알림 목적지는 공구 ID가 아닌 유형으로 결정한다`() {
        val destinations = mapOf(
            NotificationType.CATEGORY_NEW_GROUP_BUY to NotificationDestination.GROUP_BUY_DETAIL,
            NotificationType.GROUP_BUY_CANCELED to NotificationDestination.GROUP_BUY_DETAIL,
            NotificationType.GROUP_BUY_DEADLINE_REMINDER to NotificationDestination.GROUP_BUY_DETAIL,
            NotificationType.FAVORITE_DEADLINE_REMINDER to NotificationDestination.GROUP_BUY_DETAIL,
            NotificationType.OWNER_PAYMENT_REVIEW_REMINDER to NotificationDestination.OWNER_PENDING_PAYMENTS,
            NotificationType.PAYMENT_REQUEST to NotificationDestination.GROUP_BUY_DETAIL,
            NotificationType.PAYMENT_CONFIRMED to NotificationDestination.GROUP_BUY_DETAIL,
            NotificationType.PAYMENT_REJECTED to NotificationDestination.GROUP_BUY_DETAIL,
        )
        assertEquals(destinations.keys, NotificationType.entries.toSet())
        destinations.forEach { (type, destination) ->
            val response = NotificationResponse(1L, null, type, "알림", fixedTime, null)
            assertEquals(destination, response.destination)
            assertEquals(destination, response.copy(groupBuyId = 42L).destination)
        }
    }

    @Test
    fun `알림은 인증한 사용자의 항목만 ID 내림차순으로 20건씩 조회한다`() {
        val owner = member("page-owner")
        val other = member("page-other")
        val group = group(owner)
        repeat(21) {
            publisher.publish(group.id, NotificationType.CATEGORY_NEW_GROUP_BUY, listOf(owner.id), "공구 등록", "page-$it")
        }
        publisher.publish(group.id, NotificationType.CATEGORY_NEW_GROUP_BUY, listOf(other.id), "다른 사용자", "other")
        val first = notifications.getList(owner.id, null)
        val cursor = assertNotNull(first.nextCursor)
        assertEquals(20, first.items.size)
        assertTrue(first.items.all { it.createdAt == fixedTime })
        assertEquals(first.items.map { it.id }.sortedDescending(), first.items.map { it.id })

        mvc.get("/notifications") { with(user(owner.id.toString())) }.andExpect {
            status { isOk() }
            jsonPath("$.items.length()") { value(20) }
            jsonPath("$.items[0].groupBuyId") { value(group.id) }
            jsonPath("$.items[0].destination") { value("GROUP_BUY_DETAIL") }
            jsonPath("$.nextCursor") { value(cursor) }
        }
        mvc.get("/notifications") {
            with(user(owner.id.toString()))
            param("cursor", cursor.toString())
        }.andExpect {
            status { isOk() }
            jsonPath("$.items.length()") { value(1) }
            jsonPath("$.nextCursor") { doesNotExist() }
        }
        mvc.get("/notifications").andExpect { status { isUnauthorized() } }
        mvc.get("/notifications") {
            with(user(owner.id.toString()))
            param("cursor", "invalid")
        }.andExpect { status { isBadRequest() } }
    }

    @Test
    fun `단건 읽음은 소유자에게만 허용하고 반복 요청에도 첫 읽음 시각을 보존한다`() {
        val recipient = member("read-recipient")
        val other = member("read-other")
        val group = group(recipient)
        publisher.publish(group.id, NotificationType.CATEGORY_NEW_GROUP_BUY, listOf(recipient.id, other.id), "공구 등록")
        publisher.publish(group.id, NotificationType.PAYMENT_REQUEST, listOf(recipient.id), "입금 요청")
        val id = notifications.getList(recipient.id, null).items.first().id

        mvc.patch("/notifications/$id") { with(user(other.id.toString())) }
            .andExpect { status { isNotFound() } }
        mvc.patch("/notifications/${Long.MAX_VALUE}") { with(user(recipient.id.toString())) }
            .andExpect { status { isNotFound() } }
        mvc.patch("/notifications/$id") { with(user(recipient.id.toString())) }
            .andExpect { status { isNoContent() } }
        assertEquals(fixedTime, notifications.getList(recipient.id, null).items.first().readAt)
        val later = fixedTime.plusMinutes(1)
        setTime(later)
        mvc.patch("/notifications/$id") { with(user(recipient.id.toString())) }
            .andExpect { status { isNoContent() } }
        assertEquals(fixedTime, notifications.getList(recipient.id, null).items.first().readAt)

        mvc.post("/notifications/read-all") { with(user(recipient.id.toString())) }
            .andExpect { status { isNoContent() } }
        assertEquals(listOf(fixedTime, later), notifications.getList(recipient.id, null).items.map { it.readAt })
        assertNull(notifications.getList(other.id, null).items.single().readAt)
    }

    @Test
    fun `종류별 설정을 적용하고 입금 요청 비활성화는 거부한다`() {
        val recipient = member("settings")
        val group = group(recipient)
        mvc.patch("/users/me/notification-settings") {
            with(user(recipient.id.toString()))
            contentType = MediaType.APPLICATION_JSON
            content = """{"pushEnabled":false,"typeEnabled":{"CATEGORY_NEW_GROUP_BUY":false}}"""
        }.andExpect {
            status { isOk() }
            jsonPath("$.typeEnabled.CATEGORY_NEW_GROUP_BUY") { value(false) }
            jsonPath("$.typeEnabled.PAYMENT_REQUEST") { value(true) }
        }
        entityManager.flush()
        entityManager.clear()
        mvc.patch("/users/me/notification-settings") {
            with(user(recipient.id.toString()))
            contentType = MediaType.APPLICATION_JSON
            content = """{"typeEnabled":{"PAYMENT_REQUEST":false}}"""
        }.andExpect { status { isBadRequest() } }
        jdbc.sql("insert into notification_disabled_type (user_id, type) values (:id, 'PAYMENT_REQUEST')")
            .param("id", recipient.id).update()
        entityManager.clear()
        mvc.get("/users/me/notification-settings") { with(user(recipient.id.toString())) }.andExpect {
            status { isOk() }
            jsonPath("$.typeEnabled.CATEGORY_NEW_GROUP_BUY") { value(false) }
            jsonPath("$.typeEnabled.PAYMENT_REQUEST") { value(true) }
        }
        publisher.publish(group.id, NotificationType.CATEGORY_NEW_GROUP_BUY, listOf(recipient.id), "공구 등록")
        publisher.publish(group.id, NotificationType.PAYMENT_REQUEST, listOf(recipient.id), "입금 요청")
        assertEquals(listOf(NotificationType.PAYMENT_REQUEST), types(recipient))
    }

    @Test
    fun `신규 공구는 카테고리 배치에서 구독자에게 한 번 알린다`() {
        val owner = member("category-owner")
        val subscriber = member("category-subscriber", Category.FOOD)
        val other = member("category-other", Category.ETC)
        entityManager.flush()
        val groupId = groupBuyService.create(
            owner.id, CreateGroupBuyRequest("신규 공구", Category.FOOD, "설명", 0,
                fixedTime.plusDays(2), listOf(OptionRequest("옵션", 1000))),
        ).id
        assertTrue(types(subscriber).isEmpty())

        setTime(fixedTime.minusSeconds(1))
        batch.publishCategories()
        assertTrue(types(subscriber).isEmpty())

        val batchTime = fixedTime.plusMinutes(1)
        setTime(batchTime)
        batch.publishCategories()
        batch.publishCategories()
        val notice = notifications.getList(subscriber.id, null).items.single()
        assertEquals(NotificationType.CATEGORY_NEW_GROUP_BUY, notice.type)
        assertEquals(groupId, notice.groupBuyId)
        assertEquals(batchTime, notice.createdAt)
        assertTrue(types(other).isEmpty())
    }

    @Test
    fun `취소됐거나 마감된 공구는 카테고리 알림 없이 대기열에서 제거한다`() {
        val owner = member("category-inactive-owner")
        val subscriber = member("category-inactive-subscriber", Category.FOOD)
        val deadline = fixedTime.plusHours(1)
        val request = CreateGroupBuyRequest(
            "등록 후 종료된 공구", Category.FOOD, "설명", 0, deadline, listOf(OptionRequest("옵션", 1000)),
        )
        entityManager.flush()
        val canceled = groupBuyService.create(owner.id, request.copy(deadline = deadline.plusDays(1))).id
        val expired = groupBuyService.create(owner.id, request).id
        val closed = groupBuyService.create(owner.id, request.copy(deadline = deadline.plusDays(1))).id
        groupBuyService.changeStatus(owner.id, canceled, ChangeStatusRequest(GroupBuyStatus.CANCELED))
        groupBuyService.changeStatus(owner.id, closed, ChangeStatusRequest(GroupBuyStatus.CLOSED))
        entityManager.flush()
        setTime(deadline)
        batch.publishCategories()

        assertTrue(types(subscriber).isEmpty())
        val pending = jdbc.sql("select count(*) from notification_category_queue where group_buy_id in (:ids)")
            .param("ids", listOf(canceled, expired, closed)).query(Int::class.java).single()
        assertEquals(0, pending)
    }

    @Test
    fun `마감 24시간 경계에서 개설자와 참여자 및 미참여 찜 사용자에게 알린다`() {
        val owner = member("deadline-owner")
        val participant = member("deadline-participant")
        val favorite = member("deadline-favorite")
        val now = fixedTime
        val deadline = now.plusHours(24)
        val group = group(owner, deadline)
        participations.save(Participation(participant, group))
        favorites.add(participant.id, group.id)
        favorites.add(favorite.id, group.id)
        entityManager.flush()
        entityManager.clear()
        val storedDeadline = jdbc.sql("select deadline from group_buy where id = :id")
            .param("id", group.id)
            .query { rs, _ -> rs.getObject("deadline", LocalDateTime::class.java) }
            .single()
        assertEquals(deadline, storedDeadline, "Stored deadline must match the batch's wall-clock time")

        setTime(now.minusSeconds(1))
        batch.publishDeadlines()
        assertTrue(types(owner).isEmpty())
        assertTrue(types(participant).isEmpty())
        assertTrue(types(favorite).isEmpty())
        setTime(now)
        batch.publishDeadlines()
        batch.publishDeadlines()
        assertEquals(listOf(NotificationType.GROUP_BUY_DEADLINE_REMINDER), types(owner))
        assertEquals(listOf(NotificationType.GROUP_BUY_DEADLINE_REMINDER), types(participant))
        assertEquals(listOf(NotificationType.FAVORITE_DEADLINE_REMINDER), types(favorite))
    }

    @Test
    fun `후보 조회 후 마감에 도달하면 모집 중이어도 임박 알림을 보내지 않는다`() {
        val owner = member("deadline-expired-owner")
        val favorite = member("deadline-expired-favorite")
        val deadline = fixedTime.plusDays(1)
        val group = group(owner, deadline)
        favorites.add(favorite.id, group.id)
        entityManager.flush()
        val candidateTime = deadline.minusSeconds(1)
        assertTrue(
            group.id in audience.deadlineCandidates(
                candidateTime, candidateTime.plus(properties.groupBuyDeadlineLead),
                NotificationType.GROUP_BUY_DEADLINE_REMINDER, group.id - 1, 1,
            ),
        )
        given(notificationClock.instant()).willReturn(
            candidateTime.toInstant(ZoneOffset.UTC),
            deadline.toInstant(ZoneOffset.UTC),
        )

        batch.publishDeadlines()

        assertTrue(types(owner).isEmpty())
        assertTrue(types(favorite).isEmpty())
    }

    @Test
    fun `기존 취소 처리에서 참여자에게 알린다`() {
        val owner = member("cancel-owner")
        val participant = member("cancel-participant")
        val group = group(owner)
        participations.save(Participation(participant, group))
        groupBuyService.changeStatus(owner.id, group.id, ChangeStatusRequest(GroupBuyStatus.CANCELED))
        assertEquals(GroupBuyStatus.CANCELED, group.status)
        assertEquals(listOf(NotificationType.GROUP_BUY_CANCELED), types(participant))
        assertTrue(types(owner).isEmpty())
    }

    @Test
    fun `미확인 입금은 공구가 여러 개여도 개설자에게 날짜별 한 번 알린다`() {
        val owner = member("payment-owner")
        val payer = member("payment-payer")
        val pendingOwner = member("unreported-owner")
        val first = group(owner)
        participations.save(Participation(payer, first).apply {
            settle(1000)
            payments.single().report(fixedTime)
        })
        participations.save(Participation(payer, group(owner)).apply {
            settle(1000)
            payments.single().report(fixedTime)
        })
        participations.save(Participation(payer, group(pendingOwner)).apply { settle(1000) })
        entityManager.flush()
        val morning = fixedTime.toLocalDate().atTime(9, 0)
        setTime(morning.minusSeconds(1))
        scheduler.publishOwnerPaymentReminders()
        assertTrue(types(owner).isEmpty())

        val retry = morning.plusMinutes(15)
        setTime(retry)
        scheduler.publishOwnerPaymentReminders()
        setTime(retry.plusMinutes(15))
        scheduler.publishOwnerPaymentReminders()
        assertNull(notifications.getList(owner.id, null).items.single().groupBuyId)
        assertTrue(types(pendingOwner).isEmpty())
        mvc.get("/notifications") { with(user(owner.id.toString())) }.andExpect {
            status { isOk() }
            jsonPath("$.items[0].destination") { value("OWNER_PENDING_PAYMENTS") }
            jsonPath("$.items[0].groupBuyId") { value(nullValue()) }
        }
        val nextRun = morning.plusDays(3)
        setTime(nextRun)
        scheduler.publishOwnerPaymentReminders()
        val reminders = notifications.getList(owner.id, null).items
        assertEquals(List(2) { NotificationType.OWNER_PAYMENT_REVIEW_REMINDER }, reminders.map { it.type })
        assertEquals(listOf(nextRun, retry), reminders.map { it.createdAt })
    }

    private fun setTime(time: LocalDateTime) {
        given(notificationClock.instant()).willReturn(time.toInstant(ZoneOffset.UTC))
    }

    private fun member(name: String, vararg categories: Category): User =
        users.save(User(email = "notifications-$name@test.gsm.hs.kr", name = name, subscribedCategories = categories.toMutableSet()))

    private fun group(owner: User, deadline: LocalDateTime = fixedTime.plusDays(2)): GroupBuy =
        groupBuys.save(GroupBuy(owner, "테스트 공구", Category.FOOD, "설명", 0, deadline))

    private fun types(user: User): List<NotificationType> = notifications.getList(user.id, null).items.map { it.type }
}
