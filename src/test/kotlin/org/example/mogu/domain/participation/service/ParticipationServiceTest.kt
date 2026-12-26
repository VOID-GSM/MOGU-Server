package org.example.mogu.domain.participation.service

import jakarta.persistence.EntityManager
import org.example.mogu.domain.groupbuy.dto.request.OrderItemRequest
import org.example.mogu.domain.groupbuy.dto.request.SettlementRequest
import org.example.mogu.domain.groupbuy.entity.Category
import org.example.mogu.domain.groupbuy.entity.GroupBuy
import org.example.mogu.domain.groupbuy.entity.GroupBuyStatus
import org.example.mogu.domain.groupbuy.entity.PickupSlot
import org.example.mogu.domain.groupbuy.exception.GroupBuyCanceledException
import org.example.mogu.domain.groupbuy.exception.GroupBuyNotJoinableException
import org.example.mogu.domain.groupbuy.exception.PickupSlotNotFoundException
import org.example.mogu.domain.groupbuy.exception.SoldOutOptionException
import org.example.mogu.domain.groupbuy.repository.GroupBuyRepository
import org.example.mogu.domain.groupbuy.repository.PickupSlotRepository
import org.example.mogu.domain.groupbuy.service.GroupBuyOrderService
import org.example.mogu.domain.participation.dto.request.ParticipationItemsRequest
import org.example.mogu.domain.participation.dto.request.SelectPickupSlotRequest
import org.example.mogu.domain.participation.entity.PaymentStatus
import org.example.mogu.domain.participation.exception.AlreadyParticipatedException
import org.example.mogu.domain.participation.exception.InvalidPaymentStatusChangeException
import org.example.mogu.domain.participation.exception.ParticipationNotFoundException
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

@SpringBootTest
@Transactional
class ParticipationServiceTest @Autowired constructor(
    private val participationService: ParticipationService,
    private val groupBuyOrderService: GroupBuyOrderService,
    private val userRepository: UserRepository,
    private val groupBuyRepository: GroupBuyRepository,
    private val pickupSlotRepository: PickupSlotRepository,
    private val participationRepository: ParticipationRepository,
    private val entityManager: EntityManager,
) {
    @Test
    fun `공구에 참여하면 고른 옵션과 수량이 저장된다`() {
        val groupBuy = saveGroupBuy(saveUser("owner"))
        val user = saveUser("user")
        val (snack, drink) = groupBuy.options

        participationService.participate(user.id, groupBuy.id, itemsOf(snack.id to 2, drink.id to 1))
        clearContext()

        val my = participationService.getMyParticipation(user.id, groupBuy.id)
        assertEquals(listOf(2, 1), my.items.map { it.quantity })
        assertEquals(3500L, my.itemsAmount)
    }

    @Test
    fun `같은 공구에 두 번 참여할 수 없다`() {
        val groupBuy = saveGroupBuy(saveUser("owner"))
        val user = saveUser("user")
        val request = itemsOf(groupBuy.options.first().id to 1)
        participationService.participate(user.id, groupBuy.id, request)

        assertFailsWith<AlreadyParticipatedException> {
            participationService.participate(user.id, groupBuy.id, request)
        }
    }

    @Test
    fun `모집 마감이거나 마감 시각이 지난 공구에는 참여할 수 없다`() {
        val closed = saveGroupBuy(saveUser("owner")).apply { changeStatus(GroupBuyStatus.CLOSED) }
        val expired = saveGroupBuy(saveUser("owner2"), deadline = LocalDateTime.now().minusMinutes(1))
        val user = saveUser("user")

        assertFailsWith<GroupBuyNotJoinableException> {
            participationService.participate(user.id, closed.id, itemsOf(closed.options.first().id to 1))
        }
        assertFailsWith<GroupBuyNotJoinableException> {
            participationService.participate(user.id, expired.id, itemsOf(expired.options.first().id to 1))
        }
    }

    @Test
    fun `품절된 옵션으로는 참여할 수 없다`() {
        val groupBuy = saveGroupBuy(saveUser("owner"))
        val snack = groupBuy.options.first().apply { soldOut = true }

        assertFailsWith<SoldOutOptionException> {
            participationService.participate(saveUser("user").id, groupBuy.id, itemsOf(snack.id to 1))
        }
    }

    @Test
    fun `참여 옵션을 바꾸면 기존 항목이 새 항목으로 교체된다`() {
        val groupBuy = saveGroupBuy(saveUser("owner"))
        val user = saveUser("user")
        val (snack, drink) = groupBuy.options
        participationService.participate(user.id, groupBuy.id, itemsOf(snack.id to 2))
        clearContext()

        participationService.changeItems(user.id, groupBuy.id, itemsOf(drink.id to 3))
        clearContext()

        val my = participationService.getMyParticipation(user.id, groupBuy.id)
        assertEquals(listOf(drink.id), my.items.map { it.optionId })
        assertEquals(4500L, my.itemsAmount)
    }

    @Test
    fun `참여를 취소하면 내 참여가 사라진다`() {
        val groupBuy = saveGroupBuy(saveUser("owner"))
        val user = saveUser("user")
        participationService.participate(user.id, groupBuy.id, itemsOf(groupBuy.options.first().id to 1))
        clearContext()

        participationService.cancel(user.id, groupBuy.id)
        clearContext()

        assertFailsWith<ParticipationNotFoundException> {
            participationService.getMyParticipation(user.id, groupBuy.id)
        }
    }

    @Test
    fun `정산 후 생긴 입금 내역을 입금 신고하면 신고 상태가 되고 두 번 신고할 수 없다`() {
        val owner = saveUser("owner")
        val groupBuy = saveGroupBuy(owner)
        val user = saveUser("user")
        participationService.participate(user.id, groupBuy.id, itemsOf(groupBuy.options.first().id to 2))
        groupBuy.changeStatus(GroupBuyStatus.CLOSED)
        clearContext()
        groupBuyOrderService.settle(owner.id, groupBuy.id, SettlementRequest(3000))
        clearContext()

        val payment = participationService.getMyParticipation(user.id, groupBuy.id).payments.single()
        assertEquals(PaymentStatus.PENDING, payment.status)
        assertEquals(5000L, payment.amount)

        participationService.reportPayment(user.id, groupBuy.id, payment.id)
        clearContext()

        val reported = participationService.getMyParticipation(user.id, groupBuy.id).payments.single()
        assertEquals(PaymentStatus.REPORTED, reported.status)
        assertFailsWith<InvalidPaymentStatusChangeException> {
            participationService.reportPayment(user.id, groupBuy.id, payment.id)
        }
    }

    @Test
    fun `취소된 공구에서는 입금 신고를 할 수 없다`() {
        val owner = saveUser("owner")
        val groupBuy = saveGroupBuy(owner)
        val user = saveUser("user")
        participationService.participate(user.id, groupBuy.id, itemsOf(groupBuy.options.first().id to 2))
        groupBuy.changeStatus(GroupBuyStatus.CLOSED)
        clearContext()
        groupBuyOrderService.settle(owner.id, groupBuy.id, SettlementRequest(3000))
        val payment = participationService.getMyParticipation(user.id, groupBuy.id).payments.single()
        groupBuyRepository.findById(groupBuy.id).orElseThrow().changeStatus(GroupBuyStatus.CANCELED)
        clearContext()

        assertFailsWith<GroupBuyCanceledException> {
            participationService.reportPayment(user.id, groupBuy.id, payment.id)
        }
    }

    @Test
    fun `수령 시간대는 같은 공구의 시간대만 고를 수 있다`() {
        val groupBuy = saveGroupBuy(saveUser("owner"))
        val other = saveGroupBuy(saveUser("owner2"))
        val user = saveUser("user")
        participationService.participate(user.id, groupBuy.id, itemsOf(groupBuy.options.first().id to 1))
        val slot = saveSlot(groupBuy)
        val otherSlot = saveSlot(other)

        assertNull(participationService.getMyParticipation(user.id, groupBuy.id).pickupSlot)

        participationService.selectPickupSlot(user.id, groupBuy.id, SelectPickupSlotRequest(slot.id))
        clearContext()
        assertEquals(slot.id, participationService.getMyParticipation(user.id, groupBuy.id).pickupSlot?.id)

        assertFailsWith<PickupSlotNotFoundException> {
            participationService.selectPickupSlot(user.id, groupBuy.id, SelectPickupSlotRequest(otherSlot.id))
        }
    }

    private fun itemsOf(vararg items: Pair<Long, Int>) =
        ParticipationItemsRequest(items.map { (optionId, quantity) -> OrderItemRequest(optionId, quantity) })

    private fun saveUser(key: String): User =
        userRepository.save(User(email = "$key@test.gsm.hs.kr", name = key))

    private fun saveGroupBuy(owner: User, deadline: LocalDateTime = LocalDateTime.now().plusDays(1)): GroupBuy {
        val groupBuy = GroupBuy(owner, "공구", Category.FOOD, "설명", 3000, deadline)
        groupBuy.addOption("과자", 1000)
        groupBuy.addOption("음료", 1500)
        return groupBuyRepository.save(groupBuy)
    }

    private fun saveSlot(groupBuy: GroupBuy): PickupSlot {
        val start = LocalDateTime.now().plusDays(2)
        return pickupSlotRepository.save(PickupSlot(groupBuy, start, start.plusHours(1), "기숙사 1층"))
    }

    private fun clearContext() {
        entityManager.flush()
        entityManager.clear()
    }
}
