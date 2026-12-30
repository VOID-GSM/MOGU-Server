package org.example.mogu.domain.groupbuy.service

import org.example.mogu.domain.groupbuy.dto.request.ChangeStatusRequest
import org.example.mogu.domain.groupbuy.dto.request.SettlementRequest
import org.example.mogu.domain.groupbuy.entity.Category
import org.example.mogu.domain.groupbuy.entity.GroupBuy
import org.example.mogu.domain.groupbuy.entity.GroupBuyOption
import org.example.mogu.domain.groupbuy.entity.GroupBuyStatus
import org.example.mogu.domain.groupbuy.exception.GroupBuyNotSettleableException
import org.example.mogu.domain.groupbuy.repository.GroupBuyRepository
import org.example.mogu.domain.groupbuy.repository.getGroupBuy
import org.example.mogu.domain.participation.entity.Participation
import org.example.mogu.domain.participation.entity.PaymentStatus
import org.example.mogu.domain.participation.repository.ParticipationRepository
import org.example.mogu.domain.participation.service.ParticipationService
import org.example.mogu.domain.user.entity.User
import org.example.mogu.domain.user.repository.UserRepository
import org.example.mogu.global.exception.MoguException
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.http.HttpStatus
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionTemplate
import java.time.LocalDateTime
import java.util.UUID
import java.util.concurrent.Callable
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

import org.example.mogu.domain.groupbuy.dto.request.UpdateGroupBuyRequest
import org.example.mogu.domain.groupbuy.exception.ShippingFeeIncreaseNotAllowedException
import org.example.mogu.domain.groupbuy.repository.getGroupBuyForUpdate

@SpringBootTest
class GroupBuyOrderConcurrencyTest @Autowired constructor(
    private val groupBuyOrderService: GroupBuyOrderService,
    private val groupBuyService: GroupBuyService,
    private val participationService: ParticipationService,
    private val userRepository: UserRepository,
    private val groupBuyRepository: GroupBuyRepository,
    private val participationRepository: ParticipationRepository,
    transactionManager: PlatformTransactionManager,
) {
    private val tx = TransactionTemplate(transactionManager)
    private val userIds = mutableListOf<Long>()
    private var ownerId = 0L
    private var groupBuyId = 0L

    @AfterEach
    fun cleanUp() {
        tx.executeWithoutResult {
            participationRepository.deleteAll(participationRepository.findAllByGroupBuyIdOrderById(groupBuyId))
        }
        tx.executeWithoutResult { groupBuyRepository.deleteById(groupBuyId) }
        tx.executeWithoutResult { userRepository.deleteAllById(userIds) }
    }

    @Test
    fun `정산 요청이 동시에 두 번 들어오면 하나만 성공하고 나머지는 409로 실패한다`() {
        saveClosedGroupBuy()

        val failures = runConcurrently(
            { groupBuyOrderService.settle(ownerId, groupBuyId, SettlementRequest(4001)) },
            { groupBuyOrderService.settle(ownerId, groupBuyId, SettlementRequest(5000)) },
        )

        assertEquals(1, failures.count { it == null })
        val failure = assertIs<GroupBuyNotSettleableException>(failures.filterNotNull().single())
        assertEquals(HttpStatus.CONFLICT, failure.status)
        tx.executeWithoutResult {
            val finalShippingFee = groupBuyRepository.getGroupBuy(groupBuyId).finalShippingFee!!
            val participations = participationRepository.findAllByGroupBuyIdOrderById(groupBuyId)
            assertEquals(
                participations.sumOf { it.itemsAmount() } + finalShippingFee,
                participations.sumOf { it.finalAmount!! },
            )
            assertTrue(participations.all { it.payments.size == 1 })
        }
    }

    @Test
    fun `정산과 공구 취소가 동시에 들어와도 취소가 덮어써지지 않는다`() {
        saveClosedGroupBuy()

        val failures = runConcurrently(
            { groupBuyOrderService.settle(ownerId, groupBuyId, SettlementRequest(4001)) },
            { groupBuyService.changeStatus(ownerId, groupBuyId, ChangeStatusRequest(GroupBuyStatus.CANCELED)) },
        )

        failures[0]?.let { assertIs<GroupBuyNotSettleableException>(it) }
        assertNull(failures[1])
        assertEquals(GroupBuyStatus.CANCELED, tx.execute { groupBuyRepository.getGroupBuy(groupBuyId).status })
    }

    @Test
    fun `입금 신고와 공구 취소가 동시에 들어와도 취소된 공구에 송금 신고가 남지 않는다`() {
        saveClosedGroupBuy()
        groupBuyOrderService.settle(ownerId, groupBuyId, SettlementRequest(4001))
        val (participantId, paymentId) = tx.execute {
            participationRepository.findAllByGroupBuyIdOrderById(groupBuyId).first().let { it.user.id to it.payments.single().id }
        }

        val failures = runConcurrently(
            { participationService.reportPayment(participantId, groupBuyId, paymentId) },
            { groupBuyService.changeStatus(ownerId, groupBuyId, ChangeStatusRequest(GroupBuyStatus.CANCELED)) },
        )

        assertEquals(1, failures.count { it == null })
        tx.executeWithoutResult {
            val status = groupBuyRepository.getGroupBuy(groupBuyId).status
            val paymentStatus = participationRepository.findAllByGroupBuyIdOrderById(groupBuyId).first().payments.single().status
            assertTrue(status != GroupBuyStatus.CANCELED || paymentStatus != PaymentStatus.REPORTED)
        }
    }

    private fun saveClosedGroupBuy() {
        tx.executeWithoutResult {
            val owner = saveUser()
            val groupBuy = GroupBuy(owner, "공구", Category.FOOD, "설명", 5000, LocalDateTime.now().plusDays(1))
            groupBuy.addOption("과자", 1000)
            groupBuy.addOption("음료", 1500)
            groupBuy.changeStatus(GroupBuyStatus.CLOSED)
            groupBuyRepository.save(groupBuy)
            val (snack, drink) = groupBuy.options
            participate(saveUser(), groupBuy, snack to 2)
            participate(saveUser(), groupBuy, snack to 1, drink to 2)
            ownerId = owner.id
            groupBuyId = groupBuy.id
        }
    }

    private fun saveUser(): User {
        val key = UUID.randomUUID().toString()
        return userRepository.save(User(email = "$key@test.gsm.hs.kr", name = "동시성")).also { userIds.add(it.id) }
    }

    private fun participate(user: User, groupBuy: GroupBuy, vararg items: Pair<GroupBuyOption, Int>) {
        val participation = Participation(user, groupBuy)
        items.forEach { (option, quantity) -> participation.addItem(option, quantity) }
        participationRepository.save(participation)
    }

    private fun runConcurrently(vararg tasks: () -> Unit): List<MoguException?> {
        val ready = CountDownLatch(tasks.size)
        val start = CountDownLatch(1)
        val executor = Executors.newFixedThreadPool(tasks.size)
        try {
            val futures = tasks.map { task ->
                executor.submit(
                    Callable {
                        ready.countDown()
                        start.await()
                        try {
                            task()
                            null
                        } catch (e: MoguException) {
                            e
                        }
                    },
                )
            }
            ready.await()
            start.countDown()
            return futures.map { it.get(10, TimeUnit.SECONDS) }
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    fun `참여가 커밋되기 전에 배송비 인상이 들어오면 참여 커밋을 기다렸다가 409로 실패한다`() {
        saveRecruitingGroupBuy()
        val participantId = tx.execute { saveUser().id }!!
        val locked = CountDownLatch(1)
        val release = CountDownLatch(1)
        val executor = Executors.newFixedThreadPool(2)
        try {
            val participation = executor.submit {
                tx.executeWithoutResult {
                    val groupBuy = groupBuyRepository.getGroupBuyForUpdate(groupBuyId)
                    participationRepository.save(Participation(userRepository.getReferenceById(participantId), groupBuy))
                    locked.countDown()
                    release.await(10, TimeUnit.SECONDS)
                }
            }
            locked.await(10, TimeUnit.SECONDS)
            val update = executor.submit(
                Callable {
                    runCatching {
                        groupBuyService.update(ownerId, groupBuyId, UpdateGroupBuyRequest(shippingFee = 9000))
                    }.exceptionOrNull()
                },
            )
            Thread.sleep(500) // 인상 요청이 공구 행 락에서 기다리게 한다
            release.countDown()
            participation.get(10, TimeUnit.SECONDS)

            assertIs<ShippingFeeIncreaseNotAllowedException>(update.get(10, TimeUnit.SECONDS))
        } finally {
            executor.shutdownNow()
        }
        assertEquals(5000, tx.execute { groupBuyRepository.getGroupBuy(groupBuyId).shippingFee })
    }

    private fun saveRecruitingGroupBuy() {
        tx.executeWithoutResult {
            val owner = saveUser()
            val groupBuy = GroupBuy(owner, "공구", Category.FOOD, "설명", 5000, LocalDateTime.now().plusDays(1))
            groupBuy.addOption("과자", 1000)
            groupBuyRepository.save(groupBuy)
            ownerId = owner.id
            groupBuyId = groupBuy.id
        }
    }
}
