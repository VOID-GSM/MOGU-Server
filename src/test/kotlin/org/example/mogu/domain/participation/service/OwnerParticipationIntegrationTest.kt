package org.example.mogu.domain.participation.service

import org.example.mogu.domain.groupbuy.dto.request.ChangeStatusRequest
import org.example.mogu.domain.groupbuy.dto.request.SettlementRequest
import org.example.mogu.domain.groupbuy.entity.Category
import org.example.mogu.domain.groupbuy.entity.GroupBuy
import org.example.mogu.domain.groupbuy.entity.GroupBuyStatus
import org.example.mogu.domain.groupbuy.exception.GroupBuyNotCancelableException
import org.example.mogu.domain.groupbuy.exception.GroupBuyCanceledException
import org.example.mogu.domain.groupbuy.exception.InvalidGroupBuyStatusChangeException
import org.example.mogu.domain.groupbuy.repository.GroupBuyRepository
import org.example.mogu.domain.groupbuy.service.GroupBuyOrderService
import org.example.mogu.domain.groupbuy.service.GroupBuyService
import org.example.mogu.domain.participation.entity.Participation
import org.example.mogu.domain.participation.entity.PaymentStatus
import org.example.mogu.domain.participation.exception.AlreadyRefundedException
import org.example.mogu.domain.participation.exception.InvalidPaymentStatusChangeException
import org.example.mogu.domain.participation.exception.ParticipationNotCancelableException
import org.example.mogu.domain.participation.exception.PaymentNotRefundableException
import org.example.mogu.domain.participation.exception.PickupStatusNotChangeableException
import org.example.mogu.domain.participation.repository.ParticipationRepository
import org.example.mogu.domain.user.entity.User
import org.example.mogu.domain.user.repository.UserRepository
import org.example.mogu.global.security.AccessTokenIssuer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.http.HttpMethod
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.patch
import org.springframework.test.web.servlet.post
import org.springframework.test.web.servlet.put
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionTemplate
import java.time.LocalDateTime
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull

@SpringBootTest
@AutoConfigureMockMvc
class OwnerParticipationIntegrationTest @Autowired constructor(
    private val service: OwnerParticipationService,
    private val participationService: ParticipationService,
    private val orders: GroupBuyOrderService,
    private val groupBuys: GroupBuyService,
    private val groupBuyRepository: GroupBuyRepository,
    private val participations: ParticipationRepository,
    private val users: UserRepository,
    private val jdbc: JdbcTemplate,
    private val mockMvc: MockMvc,
    private val tokens: AccessTokenIssuer,
    transactionManager: PlatformTransactionManager,
) {
    private val tx = TransactionTemplate(transactionManager)
    private val groupIds = mutableListOf<Long>()
    private val userIds = mutableListOf<Long>()

    @AfterEach
    fun cleanUp() {
        tx.executeWithoutResult {
            for (id in groupIds) {
                jdbc.update("delete r from refund r join payment pay on pay.id = r.payment_id join participation p on p.id = pay.participation_id where p.group_buy_id = ?", id)
                jdbc.update("delete pay from payment pay join participation p on p.id = pay.participation_id where p.group_buy_id = ?", id)
                jdbc.update("delete i from participation_item i join participation p on p.id = i.participation_id where p.group_buy_id = ?", id)
                jdbc.update("delete from participation where group_buy_id = ?", id)
                groupBuyRepository.deleteById(id)
            }
            users.deleteAllById(userIds)
        }
    }

    @Test
    fun `관리 API는 모두 JWT와 공구 소유권이 필요하고 타 공구 참여는 찾을 수 없다`() {
        val fixture = fixture(1)
        val other = fixture(1)
        val participation = fixture.entries.single()
        val base = "/api/v1/group-buys/${fixture.groupId}/participations"
        val targets = listOf(
            Triple(HttpMethod.GET, base, null),
            Triple(HttpMethod.PATCH, "$base/${participation.id}/payments/${participation.paymentId}", """{"status":"CONFIRMED"}"""),
            Triple(HttpMethod.POST, "$base/${participation.id}/cancellation", null),
            Triple(HttpMethod.POST, "$base/${participation.id}/refunds", """{"paymentId":${participation.paymentId}}"""),
            Triple(HttpMethod.PUT, "$base/${participation.id}/pickup-status", """{"pickedUp":true}"""),
        )
        val nonOwner = tokens.issue(other.ownerId)
        for ((method, path, body) in targets) {
            fun incoming() = request(method, path).apply { body?.let { contentType(MediaType.APPLICATION_JSON).content(it) } }
            mockMvc.perform(incoming()).andExpect { assertEquals(401, it.response.status) }
            mockMvc.perform(incoming().header("Authorization", "Bearer $nonOwner"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"))
        }
        val owner = tokens.issue(fixture.ownerId)
        mockMvc.get(base) {
            header("Authorization", "Bearer $owner")
            param("size", "51")
        }.andExpect {
            status { isBadRequest() }
            jsonPath("$.code") { value("BAD_REQUEST") }
        }
        mockMvc.patch("$base/${other.entries.single().id}/payments/${other.entries.single().paymentId}") {
            header("Authorization", "Bearer $owner")
            contentType = MediaType.APPLICATION_JSON
            content = """{"status":"CONFIRMED"}"""
        }.andExpect { status { isNotFound() } }
        mockMvc.patch("$base/${participation.id}/payments/${other.entries.single().paymentId}") {
            header("Authorization", "Bearer $owner")
            contentType = MediaType.APPLICATION_JSON
            content = """{"status":"CONFIRMED"}"""
        }.andExpect { status { isNotFound() } }
    }

    @Test
    fun `목록은 참여 단위로 필터링하고 커서 뒤에 남은 참여만 조회한다`() {
        val fixture = fixture(3)
        val (first, second, third) = fixture.entries
        report(fixture, third)
        val page = service.getList(fixture.ownerId, fixture.groupId, PaymentStatus.PENDING, false, null, 1)
        assertEquals(listOf(second.id), page.items.map { it.id })
        assertEquals(second.id, page.nextCursor)
        assertEquals(2, page.items.single().items.single().quantity)
        assertEquals(second.amount, page.items.single().finalAmount)
        val next = service.getList(fixture.ownerId, fixture.groupId, PaymentStatus.PENDING, false, page.nextCursor, 1)
        assertEquals(listOf(first.id), next.items.map { it.id })
        assertNull(next.nextCursor)
    }

    @Test
    fun `개설자 API는 목록과 처리 후 공구 상태 및 원입금 기준 환불액을 응답한다`() {
        val fixture = fixture(2)
        val (first, second) = fixture.entries
        val base = "/api/v1/group-buys/${fixture.groupId}/participations"
        val bearer = "Bearer ${tokens.issue(fixture.ownerId)}"
        report(fixture, first)
        mockMvc.get(base) {
            header("Authorization", bearer)
            param("paymentStatus", "REPORTED")
        }.andExpect {
            status { isOk() }
            jsonPath("$.items.length()") { value(1) }
            jsonPath("$.items[0].payment.status") { value("REPORTED") }
            jsonPath("$.items[0].items[0].quantity") { value(2) }
        }
        mockMvc.post("$base/${second.id}/cancellation") {
            header("Authorization", bearer)
        }.andExpect { status { isConflict() } }
        mockMvc.patch("$base/${first.id}/payments/${first.paymentId}") {
            header("Authorization", bearer)
            contentType = MediaType.APPLICATION_JSON
            content = """{"status":"CONFIRMED"}"""
        }.andExpect {
            status { isOk() }
            jsonPath("$.groupBuyStatus") { value("CLOSED") }
        }
        report(fixture, second)
        decide(fixture, second, PaymentStatus.CONFIRMED)
        groupBuys.changeStatus(fixture.ownerId, fixture.groupId, ChangeStatusRequest(GroupBuyStatus.ORDER_COMPLETED))
        service.changePickupStatus(fixture.ownerId, fixture.groupId, second.id, true)
        mockMvc.put("$base/${first.id}/pickup-status") {
            header("Authorization", bearer)
            contentType = MediaType.APPLICATION_JSON
            content = "{}"
        }.andExpect { status { isBadRequest() } }
        mockMvc.put("$base/${first.id}/pickup-status") {
            header("Authorization", bearer)
            contentType = MediaType.APPLICATION_JSON
            content = """{"pickedUp":true}"""
        }.andExpect {
            status { isOk() }
            jsonPath("$.groupBuyStatus") { value("COMPLETED") }
        }
        mockMvc.post("$base/${first.id}/refunds") {
            header("Authorization", bearer)
            contentType = MediaType.APPLICATION_JSON
            content = """{"paymentId":${first.paymentId}}"""
        }.andExpect { status { isConflict() } }
    }

    @Test
    fun `참여 취소는 송금 신고를 보호하고 다른 입금 기록은 보존한다`() {
        val fixture = fixture(2)
        val (first, second) = fixture.entries
        report(fixture, first)
        assertFailsWith<ParticipationNotCancelableException> { service.cancel(fixture.ownerId, fixture.groupId, first.id) }
        decide(fixture, first, PaymentStatus.CONFIRMED)
        assertFailsWith<ParticipationNotCancelableException> { service.cancel(fixture.ownerId, fixture.groupId, first.id) }
        assertFailsWith<ParticipationNotCancelableException> { service.cancel(fixture.ownerId, fixture.groupId, second.id) }

        assertEquals(GroupBuyStatus.CLOSED, status(fixture))
        assertFailsWith<InvalidGroupBuyStatusChangeException> {
            groupBuys.changeStatus(fixture.ownerId, fixture.groupId, ChangeStatusRequest(GroupBuyStatus.ORDER_COMPLETED))
        }
        assertEquals(PaymentStatus.PENDING.name, jdbc.queryForObject("select status from payment where id = ?", String::class.java, second.paymentId))
        val remaining = service.getList(fixture.ownerId, fixture.groupId, null, null, null, 20).items
        assertEquals(listOf(second.amount, first.amount), remaining.map { it.finalAmount })
        assertEquals(1000, groupBuyRepository.findById(fixture.groupId).orElseThrow().finalShippingFee)
    }

    @Test
    fun `마지막 입금 확인과 수령 완료가 공구를 전환하고 완료된 수령 재요청은 성공한다`() {
        val fixture = fixture(2)
        val (first, second) = fixture.entries
        assertFailsWith<InvalidGroupBuyStatusChangeException> {
            groupBuys.changeStatus(fixture.ownerId, fixture.groupId, ChangeStatusRequest(GroupBuyStatus.COMPLETED))
        }
        assertEquals(GroupBuyStatus.CLOSED, status(fixture))
        fixture.entries.forEach { report(fixture, it) }
        assertFailsWith<InvalidGroupBuyStatusChangeException> {
            groupBuys.changeStatus(fixture.ownerId, fixture.groupId, ChangeStatusRequest(GroupBuyStatus.PAYMENT_COMPLETED))
        }
        assertEquals(GroupBuyStatus.CLOSED, decide(fixture, first, PaymentStatus.CONFIRMED).groupBuyStatus)
        assertEquals(GroupBuyStatus.PAYMENT_COMPLETED, decide(fixture, second, PaymentStatus.CONFIRMED).groupBuyStatus)
        assertFailsWith<InvalidGroupBuyStatusChangeException> {
            groupBuys.changeStatus(fixture.ownerId, fixture.groupId, ChangeStatusRequest(GroupBuyStatus.COMPLETED))
        }
        assertFailsWith<PickupStatusNotChangeableException> {
            service.changePickupStatus(fixture.ownerId, fixture.groupId, first.id, true)
        }
        groupBuys.changeStatus(fixture.ownerId, fixture.groupId, ChangeStatusRequest(GroupBuyStatus.ORDER_COMPLETED))
        assertFailsWith<InvalidGroupBuyStatusChangeException> {
            groupBuys.changeStatus(fixture.ownerId, fixture.groupId, ChangeStatusRequest(GroupBuyStatus.COMPLETED))
        }
        assertEquals(GroupBuyStatus.ORDER_COMPLETED, service.changePickupStatus(fixture.ownerId, fixture.groupId, first.id, true).groupBuyStatus)
        assertEquals(false, service.changePickupStatus(fixture.ownerId, fixture.groupId, first.id, false).pickedUp)
        service.changePickupStatus(fixture.ownerId, fixture.groupId, first.id, true)
        assertEquals(GroupBuyStatus.COMPLETED, service.changePickupStatus(fixture.ownerId, fixture.groupId, second.id, true).groupBuyStatus)
        assertEquals(GroupBuyStatus.COMPLETED, service.changePickupStatus(fixture.ownerId, fixture.groupId, second.id, true).groupBuyStatus)
        assertFailsWith<PickupStatusNotChangeableException> { service.changePickupStatus(fixture.ownerId, fixture.groupId, second.id, false) }
        assertEquals(listOf(second.id, first.id), service.getList(fixture.ownerId, fixture.groupId, null, true, null, 20).items.map { it.id })
    }

    @Test
    fun `재신고한 입금의 반려 알림은 다시 발행되고 롤백된 결정과 알림은 함께 사라진다`() {
        val fixture = fixture(1)
        val entry = fixture.entries.single()
        repeat(2) {
            report(fixture, entry)
            decide(fixture, entry, PaymentStatus.REJECTED)
            assertFailsWith<InvalidPaymentStatusChangeException> { decide(fixture, entry, PaymentStatus.REJECTED) }
        }
        assertEquals(2L, notificationCount(fixture, entry, "PAYMENT_REJECTED"))
        report(fixture, entry)
        tx.executeWithoutResult {
            decide(fixture, entry, PaymentStatus.CONFIRMED)
            it.setRollbackOnly()
        }
        assertEquals(0L, notificationCount(fixture, entry, "PAYMENT_CONFIRMED"))
        assertEquals(GroupBuyStatus.CLOSED, status(fixture))
        assertEquals(GroupBuyStatus.PAYMENT_COMPLETED, decide(fixture, entry, PaymentStatus.CONFIRMED).groupBuyStatus)
        assertEquals(1L, notificationCount(fixture, entry, "PAYMENT_CONFIRMED"))
    }

    @Test
    fun `취소된 공구의 동시 전액 환불 요청은 원입금을 보존하고 한 건만 기록한다`() {
        val fixture = fixture(2)
        val (entry, other) = fixture.entries
        val record = { service.recordRefund(fixture.ownerId, fixture.groupId, entry.id, entry.paymentId) }
        assertFailsWith<PaymentNotRefundableException> { record() }
        report(fixture, entry)
        assertFailsWith<GroupBuyNotCancelableException> {
            groupBuys.changeStatus(fixture.ownerId, fixture.groupId, ChangeStatusRequest(GroupBuyStatus.CANCELED))
        }
        decide(fixture, entry, PaymentStatus.CONFIRMED)
        assertFailsWith<PaymentNotRefundableException> { record() }
        groupBuys.changeStatus(fixture.ownerId, fixture.groupId, ChangeStatusRequest(GroupBuyStatus.CANCELED))
        assertFailsWith<GroupBuyCanceledException> { report(fixture, other) }
        assertFailsWith<GroupBuyCanceledException> { decide(fixture, entry, PaymentStatus.CONFIRMED) }
        assertFailsWith<GroupBuyCanceledException> { service.changePickupStatus(fixture.ownerId, fixture.groupId, entry.id, true) }
        assertFailsWith<GroupBuyCanceledException> { service.changePickupStatus(fixture.ownerId, fixture.groupId, entry.id, false) }

        val results = concurrently({ record().amount }, { record().amount })
        assertEquals(entry.amount, results.single { it.isSuccess }.getOrThrow())
        assertIs<AlreadyRefundedException>(results.single { it.isFailure }.exceptionOrNull())
        assertEquals(1L, jdbc.queryForObject("select count(*) from refund where payment_id = ?", Long::class.javaObjectType, entry.paymentId))
        val payment = service.getList(fixture.ownerId, fixture.groupId, null, null, null, 20).items.single { it.id == entry.id }.payment
        assertEquals(PaymentStatus.CONFIRMED, payment?.status)
        assertEquals(entry.amount, payment?.amount)
        assertEquals(GroupBuyStatus.CANCELED, status(fixture))
    }

    @Test
    fun `입금 완료 공구를 주문 전에 취소하고 전액 환불을 기록할 수 있다`() {
        val fixture = fixture(1)
        val entry = fixture.entries.single()
        report(fixture, entry)
        assertEquals(GroupBuyStatus.PAYMENT_COMPLETED, decide(fixture, entry, PaymentStatus.CONFIRMED).groupBuyStatus)
        groupBuys.changeStatus(fixture.ownerId, fixture.groupId, ChangeStatusRequest(GroupBuyStatus.CANCELED))
        assertEquals(entry.amount, service.recordRefund(fixture.ownerId, fixture.groupId, entry.id, entry.paymentId).amount)
        assertEquals(GroupBuyStatus.CANCELED, status(fixture))
    }

    @Test
    fun `주문 완료와 공구 취소가 경합하면 한 요청만 확정된다`() {
        val fixture = fixture(1)
        val entry = fixture.entries.single()
        report(fixture, entry)
        decide(fixture, entry, PaymentStatus.CONFIRMED)

        val (order, cancel) = concurrently(
            { groupBuys.changeStatus(fixture.ownerId, fixture.groupId, ChangeStatusRequest(GroupBuyStatus.ORDER_COMPLETED)) },
            { groupBuys.changeStatus(fixture.ownerId, fixture.groupId, ChangeStatusRequest(GroupBuyStatus.CANCELED)) },
        )
        if (order.isSuccess) {
            assertIs<InvalidGroupBuyStatusChangeException>(cancel.exceptionOrNull())
            assertEquals(GroupBuyStatus.ORDER_COMPLETED, status(fixture))
        } else {
            cancel.getOrThrow()
            assertIs<InvalidGroupBuyStatusChangeException>(order.exceptionOrNull())
            assertEquals(GroupBuyStatus.CANCELED, status(fixture))
        }
    }

    @Test
    fun `마지막 입금 확인과 공구 취소가 경합해도 송금 신고 보호와 원입금이 유지된다`() {
        val fixture = fixture(1)
        val entry = fixture.entries.single()
        report(fixture, entry)

        val (confirm, cancel) = concurrently(
            { decide(fixture, entry, PaymentStatus.CONFIRMED).groupBuyStatus },
            {
                groupBuys.changeStatus(fixture.ownerId, fixture.groupId, ChangeStatusRequest(GroupBuyStatus.CANCELED))
                GroupBuyStatus.CANCELED
            },
        )
        assertEquals(GroupBuyStatus.PAYMENT_COMPLETED, confirm.getOrThrow())
        if (cancel.isSuccess) {
            assertEquals(GroupBuyStatus.CANCELED, status(fixture))
        } else {
            assertIs<GroupBuyNotCancelableException>(cancel.exceptionOrNull())
            assertEquals(GroupBuyStatus.PAYMENT_COMPLETED, status(fixture))
        }
        val payment = service.getList(fixture.ownerId, fixture.groupId, null, null, null, 20).items.single().payment
        assertEquals(PaymentStatus.CONFIRMED, payment?.status)
        assertEquals(entry.amount, payment?.amount)
    }

    @Test
    fun `입금 신고와 참여 취소가 경합해도 입금 신고를 잃지 않는다`() {
        val fixture = fixture(1)
        val entry = fixture.entries.single()
        val (report, cancel) = concurrently(
            { report(fixture, entry) },
            { service.cancel(fixture.ownerId, fixture.groupId, entry.id) },
        )
        report.getOrThrow()
        assertIs<ParticipationNotCancelableException>(cancel.exceptionOrNull())
        assertEquals(PaymentStatus.REPORTED, service.getList(fixture.ownerId, fixture.groupId, null, null, null, 20).items.single().payment?.status)
    }

    private fun <T> concurrently(vararg tasks: () -> T): List<Result<T>> {
        val ready = CountDownLatch(tasks.size)
        val start = CountDownLatch(1)
        val executor = Executors.newFixedThreadPool(tasks.size)
        try {
            val futures = tasks.map { task ->
                executor.submit<Result<T>> {
                    ready.countDown()
                    start.await(10, TimeUnit.SECONDS)
                    runCatching(task)
                }
            }
            check(ready.await(10, TimeUnit.SECONDS))
            start.countDown()
            return futures.map { it.get(15, TimeUnit.SECONDS) }
        } finally {
            executor.shutdownNow()
        }
    }

    private fun fixture(count: Int): Fixture {
        val (ownerId, groupId) = requireNotNull(tx.execute {
            fun saveUser() = users.save(User(email = "${UUID.randomUUID()}@test.gsm.hs.kr", name = "사용자"))
                .also { userIds.add(it.id) }

            val owner = saveUser()
            val group = GroupBuy(owner, "공구", Category.FOOD, "설명", 1000, LocalDateTime.now().plusDays(1))
            group.addOption("과자", 2500)
            group.changeStatus(GroupBuyStatus.CLOSED)
            groupBuyRepository.save(group)
            groupIds.add(group.id)
            repeat(count) {
                val participation = Participation(saveUser(), group)
                participation.addItem(group.options.single(), 2)
                participations.save(participation)
            }
            owner.id to group.id
        })
        orders.settle(ownerId, groupId, SettlementRequest(1000))
        val entries = requireNotNull(tx.execute {
            participations.findAllByGroupBuyIdOrderById(groupId).map {
                Entry(it.id, it.user.id, it.payments.single().id, it.payments.single().amount)
            }
        })
        return Fixture(ownerId, groupId, entries)
    }

    private fun notificationCount(fixture: Fixture, entry: Entry, type: String): Long? = jdbc.queryForObject(
        "select count(*) from notification where group_buy_id = ? and user_id = ? and type = ?",
        Long::class.javaObjectType, fixture.groupId, entry.userId, type,
    )

    private fun report(fixture: Fixture, entry: Entry) =
        participationService.reportPayment(entry.userId, fixture.groupId, entry.paymentId)

    private fun decide(fixture: Fixture, entry: Entry, status: PaymentStatus) =
        service.decidePayment(fixture.ownerId, fixture.groupId, entry.id, entry.paymentId, status)

    private fun status(fixture: Fixture): GroupBuyStatus = groupBuyRepository.findById(fixture.groupId).orElseThrow().status

    private data class Fixture(val ownerId: Long, val groupId: Long, val entries: List<Entry>)

    private data class Entry(val id: Long, val userId: Long, val paymentId: Long, val amount: Long)
}
