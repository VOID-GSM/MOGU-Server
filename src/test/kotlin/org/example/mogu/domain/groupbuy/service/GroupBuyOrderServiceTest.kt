package org.example.mogu.domain.groupbuy.service

import jakarta.persistence.EntityManager
import org.example.mogu.domain.groupbuy.dto.request.SettlementRequest
import org.example.mogu.domain.groupbuy.entity.Category
import org.example.mogu.domain.groupbuy.entity.GroupBuy
import org.example.mogu.domain.groupbuy.entity.GroupBuyOption
import org.example.mogu.domain.groupbuy.entity.GroupBuyStatus
import org.example.mogu.domain.groupbuy.exception.FinalShippingFeeExceededException
import org.example.mogu.domain.groupbuy.exception.NotGroupBuyOwnerException
import org.example.mogu.domain.groupbuy.repository.GroupBuyRepository
import org.example.mogu.domain.groupbuy.repository.getGroupBuy
import org.example.mogu.domain.participation.entity.Participation
import org.example.mogu.domain.participation.repository.ParticipationRepository
import org.example.mogu.domain.user.entity.User
import org.example.mogu.domain.user.repository.UserRepository
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

@SpringBootTest
@Transactional
class GroupBuyOrderServiceTest @Autowired constructor(
    private val groupBuyOrderService: GroupBuyOrderService,
    private val userRepository: UserRepository,
    private val groupBuyRepository: GroupBuyRepository,
    private val participationRepository: ParticipationRepository,
    private val entityManager: EntityManager,
) {
    @Test
    fun `주문 집계는 옵션별 수량과 금액을 합산한다`() {
        val owner = saveUser("owner")
        val groupBuy = saveGroupBuy(owner)
        val (snack, drink) = groupBuy.options
        participate(saveUser("a"), groupBuy, snack to 2)
        participate(saveUser("b"), groupBuy, snack to 1, drink to 2)
        clearContext()

        val summary = groupBuyOrderService.getOrderSummary(owner.id, groupBuy.id)

        assertEquals(2, summary.participantCount)
        assertEquals(listOf(3, 2), summary.options.map { it.quantity })
        assertEquals(6000L, summary.totalAmount)
    }

    @Test
    fun `최종 가격을 확정하면 실제 배송비를 참여자 수로 나눠 더한다`() {
        val owner = saveUser("owner")
        val groupBuy = saveGroupBuy(owner, shippingFee = 5000).apply { changeStatus(GroupBuyStatus.CLOSED) }
        val (snack, drink) = groupBuy.options
        participate(saveUser("a"), groupBuy, snack to 2)
        participate(saveUser("b"), groupBuy, snack to 1, drink to 2)
        clearContext()

        val result = groupBuyOrderService.settle(owner.id, groupBuy.id, SettlementRequest(4001))

        assertEquals(listOf(2001, 2000), result.participants.map { it.shippingShare })
        assertEquals(listOf(4001L, 6000L), result.participants.map { it.finalAmount })
    }

    @Test
    fun `주문 집계 금액이 Int 범위를 넘어도 음수가 되지 않는다`() {
        val owner = saveUser("owner")
        val groupBuy = saveGroupBuy(owner, optionCount = 1, price = 10_000_000)
        val option = groupBuy.options.single()
        repeat(3) { index -> participate(saveUser("p$index"), groupBuy, option to 99) }
        clearContext()

        val summary = groupBuyOrderService.getOrderSummary(owner.id, groupBuy.id)

        assertEquals(2_970_000_000L, summary.options.single().amount)
        assertEquals(2_970_000_000L, summary.totalAmount)
    }

    @Test
    fun `최종 금액이 Int 범위를 넘어도 그대로 저장된다`() {
        val owner = saveUser("owner")
        val groupBuy = saveGroupBuy(owner, optionCount = 20, price = 10_000_000).apply { changeStatus(GroupBuyStatus.CLOSED) }
        participate(saveUser("a"), groupBuy, *groupBuy.options.map { it to 99 }.toTypedArray())
        clearContext()

        val result = groupBuyOrderService.settle(owner.id, groupBuy.id, SettlementRequest(3000))
        clearContext()

        val participation = participationRepository.findAllByGroupBuyIdOrderById(groupBuy.id).single()
        assertEquals(19_800_003_000L, result.participants.single().finalAmount)
        assertEquals(19_800_003_000L, participation.finalAmount)
        assertEquals(19_800_003_000L, participation.payments.single().amount)
    }

    @Test
    fun `개설자가 아니면 주문 집계를 볼 수 없다`() {
        val groupBuy = saveGroupBuy(saveUser("owner"))

        assertFailsWith<NotGroupBuyOwnerException> {
            groupBuyOrderService.getOrderSummary(saveUser("other").id, groupBuy.id)
        }
    }

    private fun saveUser(key: String): User =
        userRepository.save(User(email = "$key@test.gsm.hs.kr", name = key))

    private fun saveGroupBuy(owner: User, shippingFee: Int = 3000): GroupBuy {
        val groupBuy = GroupBuy(owner, "공구", Category.FOOD, "설명", shippingFee, LocalDateTime.now().plusDays(1))
        groupBuy.addOption("과자", 1000)
        groupBuy.addOption("음료", 1500)
        return groupBuyRepository.save(groupBuy)
    }

    private fun saveGroupBuy(owner: User, optionCount: Int, price: Int): GroupBuy {
        val groupBuy = GroupBuy(owner, "공구", Category.FOOD, "설명", 3000, LocalDateTime.now().plusDays(1))
        repeat(optionCount) { index -> groupBuy.addOption("옵션$index", price) }
        return groupBuyRepository.save(groupBuy)
    }

    private fun participate(user: User, groupBuy: GroupBuy, vararg items: Pair<GroupBuyOption, Int>) {
        val participation = Participation(user, groupBuy)
        items.forEach { (option, quantity) -> participation.addItem(option, quantity) }
        participationRepository.save(participation)
    }

    private fun clearContext() {
        entityManager.flush()
        entityManager.clear()
    }

    @Test
    fun `최종 배송비가 예상 배송비를 넘어 거부되면 정산 결과가 남지 않는다`() {
        val owner = saveUser("owner")
        val groupBuy = saveGroupBuy(owner, shippingFee = 3000).apply { changeStatus(GroupBuyStatus.CLOSED) }
        val (snack, drink) = groupBuy.options
        participate(saveUser("a"), groupBuy, snack to 2)
        participate(saveUser("b"), groupBuy, snack to 1, drink to 2)
        clearContext()

        assertFailsWith<FinalShippingFeeExceededException> {
            groupBuyOrderService.settle(owner.id, groupBuy.id, SettlementRequest(3001))
        }
        clearContext()

        assertNull(groupBuyRepository.getGroupBuy(groupBuy.id).finalShippingFee)
        val participations = participationRepository.findAllByGroupBuyIdOrderById(groupBuy.id)
        assertTrue(participations.all { it.finalAmount == null && it.payments.isEmpty() })
    }
}
