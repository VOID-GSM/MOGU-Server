package org.example.mogu.domain.notification

import org.example.mogu.domain.groupbuy.dto.request.ChangeStatusRequest
import org.example.mogu.domain.groupbuy.entity.Category
import org.example.mogu.domain.groupbuy.entity.GroupBuy
import org.example.mogu.domain.groupbuy.entity.GroupBuyStatus
import org.example.mogu.domain.groupbuy.repository.GroupBuyRepository
import org.example.mogu.domain.groupbuy.service.GroupBuyService
import org.example.mogu.domain.notification.entity.NotificationType
import org.example.mogu.domain.notification.service.NotificationPublisher
import org.example.mogu.domain.notification.service.NotificationService
import org.example.mogu.domain.participation.entity.Participation
import org.example.mogu.domain.participation.repository.ParticipationRepository
import org.example.mogu.domain.user.entity.User
import org.example.mogu.domain.user.repository.UserRepository
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.context.bean.override.convention.TestBean
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionTemplate
import java.time.Clock
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@SpringBootTest
class NotificationTransactionTest @Autowired constructor(
    transactionManager: PlatformTransactionManager,
    private val users: UserRepository,
    private val groupBuys: GroupBuyRepository,
    private val participations: ParticipationRepository,
    private val groupBuyService: GroupBuyService,
    private val publisher: NotificationPublisher,
    private val notifications: NotificationService,
) {
    @TestBean(name = "notificationClock", methodName = "fixedClock", enforceOverride = true)
    private lateinit var notificationClock: Clock

    companion object {
        @JvmStatic
        fun fixedClock(): Clock = Clock.fixed(Instant.parse("2030-01-15T12:00:00Z"), ZoneOffset.UTC)
    }

    private val tx = TransactionTemplate(transactionManager)
    private var ownerId = 0L
    private var recipientId = 0L
    private var groupBuyId = 0L

    @BeforeEach
    fun setUp() {
        tx.executeWithoutResult {
            val owner = users.save(User("${UUID.randomUUID()}@test.gsm.hs.kr", "개설자"))
            val recipient = users.save(User("${UUID.randomUUID()}@test.gsm.hs.kr", "참여자"))
            val groupBuy = groupBuys.save(
                GroupBuy(owner, "테스트 공구", Category.FOOD, "설명", 0, LocalDateTime.now(notificationClock).plusDays(2)),
            )
            participations.save(Participation(recipient, groupBuy))
            ownerId = owner.id
            recipientId = recipient.id
            groupBuyId = groupBuy.id
        }
    }

    @AfterEach
    fun cleanUp() {
        tx.executeWithoutResult {
            participations.deleteAll(participations.findAllByGroupBuyIdOrderById(groupBuyId))
            participations.flush()
            groupBuys.deleteById(groupBuyId)
            groupBuys.flush()
            users.deleteAllById(listOf(ownerId, recipientId))
        }
    }

    @Test
    fun `같은 취소 이벤트를 동시에 발행해도 공구당 한 이벤트만 확정한다`() {
        val start = CountDownLatch(1)
        Executors.newFixedThreadPool(2).use { pool ->
            val attempts = (1..2).map {
                pool.submit {
                    check(start.await(5, TimeUnit.SECONDS))
                    tx.executeWithoutResult {
                        publisher.publish(
                            groupBuyId, NotificationType.GROUP_BUY_CANCELED, listOf(ownerId, ownerId, recipientId),
                            "참여한 공구가 취소되었습니다.",
                        )
                    }
                }
            }
            start.countDown()
            attempts.forEach { it.get(10, TimeUnit.SECONDS) }
        }
        assertEquals(NotificationType.GROUP_BUY_CANCELED, notifications.getList(ownerId, null).items.single().type)
        assertEquals(NotificationType.GROUP_BUY_CANCELED, notifications.getList(recipientId, null).items.single().type)
    }

    @Test
    fun `업무가 롤백되면 알림과 이벤트 키도 함께 롤백돼 재시도할 수 있다`() {
        val cancel = ChangeStatusRequest(GroupBuyStatus.CANCELED)
        tx.executeWithoutResult {
            groupBuyService.changeStatus(ownerId, groupBuyId, cancel)
            it.setRollbackOnly()
        }

        assertEquals(GroupBuyStatus.RECRUITING, groupBuys.findById(groupBuyId).orElseThrow().status)
        assertTrue(notifications.getList(recipientId, null).items.isEmpty())

        groupBuyService.changeStatus(ownerId, groupBuyId, cancel)
        assertEquals(NotificationType.GROUP_BUY_CANCELED, notifications.getList(recipientId, null).items.single().type)
    }
}
