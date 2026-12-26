package org.example.mogu.domain.groupbuy.service

import jakarta.persistence.EntityManager
import org.example.mogu.domain.groupbuy.dto.request.CreateNoticeRequest
import org.example.mogu.domain.groupbuy.dto.request.UpdateNoticeRequest
import org.example.mogu.domain.groupbuy.entity.Category
import org.example.mogu.domain.groupbuy.entity.GroupBuy
import org.example.mogu.domain.groupbuy.exception.GroupBuyNoticeNotFoundException
import org.example.mogu.domain.groupbuy.exception.NotGroupBuyOwnerException
import org.example.mogu.domain.groupbuy.repository.GroupBuyRepository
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
class GroupBuyNoticeServiceTest @Autowired constructor(
    private val noticeService: GroupBuyNoticeService,
    private val userRepository: UserRepository,
    private val groupBuyRepository: GroupBuyRepository,
    private val entityManager: EntityManager,
) {
    @Test
    fun `개설자가 쓴 공지는 최신순으로 조회된다`() {
        val owner = saveUser("owner")
        val groupBuy = saveGroupBuy(owner)

        noticeService.create(owner.id, groupBuy.id, CreateNoticeRequest("첫 공지", "내용"))
        noticeService.create(owner.id, groupBuy.id, CreateNoticeRequest("두번째 공지", "내용"))
        clearContext()

        assertEquals(listOf("두번째 공지", "첫 공지"), noticeService.getNotices(groupBuy.id).map { it.title })
    }

    @Test
    fun `개설자가 아니면 공지를 쓸 수 없다`() {
        val groupBuy = saveGroupBuy(saveUser("owner"))

        assertFailsWith<NotGroupBuyOwnerException> {
            noticeService.create(saveUser("other").id, groupBuy.id, CreateNoticeRequest("공지", "내용"))
        }
    }

    @Test
    fun `공지 수정에서 null인 필드는 기존 값을 유지한다`() {
        val owner = saveUser("owner")
        val groupBuy = saveGroupBuy(owner)
        val notice = noticeService.create(owner.id, groupBuy.id, CreateNoticeRequest("공지", "원래 내용"))

        noticeService.update(owner.id, groupBuy.id, notice.id, UpdateNoticeRequest(title = "바꾼 공지"))
        clearContext()

        val updated = noticeService.getNotices(groupBuy.id).single()
        assertEquals("바꾼 공지", updated.title)
        assertEquals("원래 내용", updated.content)
    }

    @Test
    fun `다른 공구의 공지 id로는 수정할 수 없다`() {
        val owner = saveUser("owner")
        val groupBuy = saveGroupBuy(owner)
        val otherGroupBuy = saveGroupBuy(owner)
        val notice = noticeService.create(owner.id, otherGroupBuy.id, CreateNoticeRequest("공지", "내용"))

        assertFailsWith<GroupBuyNoticeNotFoundException> {
            noticeService.update(owner.id, groupBuy.id, notice.id, UpdateNoticeRequest(title = "바꾼 공지"))
        }
    }

    @Test
    fun `개설자가 아니면 공지를 삭제할 수 없다`() {
        val owner = saveUser("owner")
        val groupBuy = saveGroupBuy(owner)
        val notice = noticeService.create(owner.id, groupBuy.id, CreateNoticeRequest("공지", "내용"))

        assertFailsWith<NotGroupBuyOwnerException> {
            noticeService.delete(saveUser("other").id, groupBuy.id, notice.id)
        }
    }

    private fun saveUser(key: String): User =
        userRepository.save(User(email = "$key@test.gsm.hs.kr", name = key))

    private fun saveGroupBuy(owner: User): GroupBuy =
        groupBuyRepository.save(GroupBuy(owner, "공구", Category.FOOD, "설명", 3000, LocalDateTime.now().plusDays(1)))

    private fun clearContext() {
        entityManager.flush()
        entityManager.clear()
    }
}
