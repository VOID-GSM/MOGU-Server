package org.example.mogu.domain.groupbuy.service

import jakarta.persistence.EntityManager
import org.example.mogu.domain.groupbuy.dto.request.OrderItemRequest
import org.example.mogu.domain.groupbuy.dto.request.PricePreviewRequest
import org.example.mogu.domain.groupbuy.entity.Category
import org.example.mogu.domain.groupbuy.entity.GroupBuy
import org.example.mogu.domain.groupbuy.exception.SoldOutOptionException
import org.example.mogu.domain.groupbuy.repository.GroupBuyRepository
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

        assertEquals(2000, preview.itemsAmount)
        assertEquals(1000, preview.shippingShare)
        assertEquals(3000, preview.expectedAmount)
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

    private fun saveGroupBuyWithParticipants(participantCount: Int): GroupBuy {
        val groupBuy = GroupBuy(saveUser("owner"), "공구", Category.FOOD, "설명", 3000, LocalDateTime.now().plusDays(1))
        groupBuy.addOption("과자", 1000)
        groupBuyRepository.save(groupBuy)
        repeat(participantCount) { index -> participationRepository.save(Participation(saveUser("p$index"), groupBuy)) }
        return groupBuy
    }

    private fun saveUser(key: String): User =
        userRepository.save(User(email = "$key@test.gsm.hs.kr", name = key))

    private fun clearContext() {
        entityManager.flush()
        entityManager.clear()
    }
}