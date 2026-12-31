package org.example.mogu.domain.groupbuy.service

import jakarta.persistence.EntityManager
import org.example.mogu.domain.groupbuy.dto.request.ChangeStatusRequest
import org.example.mogu.domain.groupbuy.dto.request.OrderItemRequest
import org.example.mogu.domain.groupbuy.dto.request.PricePreviewRequest
import org.example.mogu.domain.groupbuy.dto.request.UpdateGroupBuyRequest
import org.example.mogu.domain.groupbuy.entity.Category
import org.example.mogu.domain.groupbuy.entity.GroupBuy
import org.example.mogu.domain.groupbuy.entity.GroupBuyStatus
import org.example.mogu.domain.groupbuy.exception.GroupBuyNotCancelableException
import org.example.mogu.domain.groupbuy.exception.GroupBuyNotJoinableException
import org.example.mogu.domain.groupbuy.exception.ShippingFeeIncreaseNotAllowedException
import org.example.mogu.domain.groupbuy.exception.SoldOutOptionException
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

@SpringBootTest
@Transactional
class GroupBuyServiceTest @Autowired constructor(
    private val groupBuyService: GroupBuyService,
    private val userRepository: UserRepository,
    private val groupBuyRepository: GroupBuyRepository,
    private val participationRepository: ParticipationRepository,
    private val entityManager: EntityManager,
) {
    @Test
    fun `참여하지 않은 사람의 가격 미리보기는 자신을 포함한 인원으로 배송비를 나눈다`() {
        val groupBuy = saveGroupBuyWithParticipants(participantCount = 2)
        val viewer = saveUser("viewer")
        val option = groupBuy.options.first()
        clearContext()

        val preview = groupBuyService.previewPrice(viewer.id, PricePreviewRequest(groupBuy.id, listOf(OrderItemRequest(option.id, 2))))

        assertEquals(2000L, preview.itemsAmount)
        assertEquals(1000, preview.shippingShare)
        assertEquals(3000L, preview.expectedAmount)
        assertEquals(3000, preview.maxShippingShare)
        assertEquals(5000L, preview.maxAmount)
    }

    @Test
    fun `가격 미리보기 금액이 Int 범위를 넘어도 음수가 되지 않는다`() {
        val groupBuy = GroupBuy(saveUser("owner"), "공구", Category.FOOD, "설명", 3000, LocalDateTime.now().plusDays(1))
        repeat(20) { index -> groupBuy.addOption("옵션$index", 10_000_000) }
        groupBuyRepository.save(groupBuy)
        val viewer = saveUser("viewer")
        clearContext()

        val preview = groupBuyService.previewPrice(
            viewer.id,
            PricePreviewRequest(groupBuy.id, groupBuy.options.map { OrderItemRequest(it.id, 99) }),
        )

        assertEquals(19_800_000_000L, preview.itemsAmount)
        assertEquals(19_800_003_000L, preview.expectedAmount)
    }

    @Test
    fun `이미 참여한 사람의 가격 미리보기는 현재 인원으로 배송비를 나눈다`() {
        val groupBuy = saveGroupBuyWithParticipants(participantCount = 2)
        val participant = participationRepository.findAllByGroupBuyIdOrderById(groupBuy.id).first().user
        val option = groupBuy.options.first()
        clearContext()

        val preview = groupBuyService.previewPrice(participant.id, PricePreviewRequest(groupBuy.id, listOf(OrderItemRequest(option.id, 1))))

        assertEquals(1500, preview.shippingShare)
    }

    @Test
    fun `상세의 예상 배송비는 가격 미리보기와 같은 기준으로 계산한다`() {
        val groupBuy = saveGroupBuyWithParticipants(participantCount = 2)
        val viewer = saveUser("viewer")
        clearContext()

        val detail = groupBuyService.getDetail(viewer.id, groupBuy.id)

        assertEquals(1000, detail.expectedShippingShare)
        assertEquals(3000, detail.maxShippingShare)
    }

    @Test
    fun `품절된 옵션은 가격 미리보기에 담을 수 없다`() {
        val groupBuy = saveGroupBuyWithParticipants(participantCount = 0)
        val option = groupBuy.options.first().apply { soldOut = true }
        clearContext()

        assertFailsWith<SoldOutOptionException> {
            groupBuyService.previewPrice(saveUser("viewer").id, PricePreviewRequest(groupBuy.id, listOf(OrderItemRequest(option.id, 1))))
        }
    }

    @Test
    fun `모집 마감이거나 마감 시각이 지난 공구는 가격 미리보기를 할 수 없다`() {
        val closed = saveGroupBuy(saveUser("owner")).apply { changeStatus(GroupBuyStatus.CLOSED) }
        val expired = saveGroupBuy(saveUser("owner2"), deadline = LocalDateTime.now().minusMinutes(1))
        val viewer = saveUser("viewer")
        clearContext()

        assertFailsWith<GroupBuyNotJoinableException> {
            groupBuyService.previewPrice(viewer.id, PricePreviewRequest(closed.id, listOf(OrderItemRequest(closed.options.first().id, 1))))
        }
        assertFailsWith<GroupBuyNotJoinableException> {
            groupBuyService.previewPrice(viewer.id, PricePreviewRequest(expired.id, listOf(OrderItemRequest(expired.options.first().id, 1))))
        }
    }

    @Test
    fun `마감 시각이 되었거나 지난 모집 중 공구만 모집 마감으로 바뀐다`() {
        val now = LocalDateTime.of(2026, 12, 21, 18, 0)
        val owner = saveUser("owner")
        val expired = saveGroupBuy(owner, deadline = now.minusMinutes(1))
        val dueNow = saveGroupBuy(owner, deadline = now)
        val open = saveGroupBuy(owner, deadline = now.plusMinutes(1))
        val canceled = saveGroupBuy(owner, deadline = now.minusMinutes(1)).apply { changeStatus(GroupBuyStatus.CANCELED) }
        clearContext()

        groupBuyService.closeExpired(now)

        assertEquals(GroupBuyStatus.CLOSED, groupBuyRepository.getGroupBuy(expired.id).status)
        assertEquals(GroupBuyStatus.CLOSED, groupBuyRepository.getGroupBuy(dueNow.id).status)
        assertEquals(GroupBuyStatus.RECRUITING, groupBuyRepository.getGroupBuy(open.id).status)
        assertEquals(GroupBuyStatus.CANCELED, groupBuyRepository.getGroupBuy(canceled.id).status)
    }

    @Test
    fun `송금 신고된 입금 내역이 있으면 공구를 취소할 수 없다`() {
        val owner = saveUser("owner")
        val groupBuy = saveSettledGroupBuy(owner, reported = true)
        clearContext()

        assertFailsWith<GroupBuyNotCancelableException> {
            groupBuyService.changeStatus(owner.id, groupBuy.id, ChangeStatusRequest(GroupBuyStatus.CANCELED))
        }
    }

    @Test
    fun `송금 신고가 없으면 정산 후에도 공구를 취소할 수 있다`() {
        val owner = saveUser("owner")
        val groupBuy = saveSettledGroupBuy(owner, reported = false)
        clearContext()

        groupBuyService.changeStatus(owner.id, groupBuy.id, ChangeStatusRequest(GroupBuyStatus.CANCELED))
        clearContext()

        assertEquals(GroupBuyStatus.CANCELED, groupBuyRepository.getGroupBuy(groupBuy.id).status)
    }

    @Test
    fun `참여자가 있는 공구는 배송비를 올릴 수 없다`() {
        val groupBuy = saveGroupBuyWithParticipants(participantCount = 1)
        clearContext()

        assertFailsWith<ShippingFeeIncreaseNotAllowedException> {
            groupBuyService.update(groupBuy.owner.id, groupBuy.id, UpdateGroupBuyRequest(shippingFee = 3001))
        }
    }

    private fun saveSettledGroupBuy(owner: User, reported: Boolean): GroupBuy {
        val groupBuy = saveGroupBuy(owner).apply {
            changeStatus(GroupBuyStatus.CLOSED)
            settle(3000)
        }
        val participation = Participation(saveUser("participant"), groupBuy).apply { addItem(groupBuy.options.first(), 1) }
        participation.settle(3000)
        if (reported) participation.payments.single().report()
        participationRepository.save(participation)
        return groupBuy
    }

    private fun saveGroupBuyWithParticipants(participantCount: Int): GroupBuy {
        val groupBuy = saveGroupBuy(saveUser("owner"))
        repeat(participantCount) { index -> participationRepository.save(Participation(saveUser("p$index"), groupBuy)) }
        return groupBuy
    }

    private fun saveGroupBuy(owner: User, deadline: LocalDateTime = LocalDateTime.now().plusDays(1)): GroupBuy {
        val groupBuy = GroupBuy(owner, "공구", Category.FOOD, "설명", 3000, deadline)
        groupBuy.addOption("과자", 1000)
        return groupBuyRepository.save(groupBuy)
    }

    private fun saveUser(key: String): User =
        userRepository.save(User(email = "$key@test.gsm.hs.kr", name = key))

    private fun clearContext() {
        entityManager.flush()
        entityManager.clear()
    }
}
