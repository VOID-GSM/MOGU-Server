package org.example.mogu.domain.groupbuy.entity

import org.example.mogu.domain.groupbuy.exception.GroupBuyNotRecruitingException
import org.example.mogu.domain.groupbuy.exception.GroupBuyNotSettleableException
import org.example.mogu.domain.groupbuy.exception.GroupBuyNotSettledException
import org.example.mogu.domain.groupbuy.exception.InvalidGroupBuyStatusChangeException
import org.example.mogu.domain.groupbuy.exception.NotGroupBuyOwnerException
import org.example.mogu.domain.user.entity.User
import java.time.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class GroupBuyTest {
    @Test
    fun `배송비는 참여자 수로 나눠 올림하고 참여자가 없으면 전액이다`() {
        assertEquals(429, groupBuy(shippingFee = 3000).shippingShare(7))
        assertEquals(3000, groupBuy(shippingFee = 3000).shippingShare(0))
    }

    @Test
    fun `확정 배송비는 나머지를 앞 참여자부터 1원씩 더해 합계가 정확히 맞는다`() {
        val shares = groupBuy(shippingFee = 3000).shippingShares(7)

        assertEquals(listOf(429, 429, 429, 429, 428, 428, 428), shares)
        assertEquals(3000, shares.sum())
    }

    @Test
    fun `상태는 다음 단계나 취소로만 바뀐다`() {
        val groupBuy = groupBuy()

        assertFailsWith<InvalidGroupBuyStatusChangeException> { groupBuy.changeStatus(GroupBuyStatus.COMPLETED) }
        groupBuy.changeStatus(GroupBuyStatus.CLOSED)
        groupBuy.changeStatus(GroupBuyStatus.CANCELED)
        assertFailsWith<InvalidGroupBuyStatusChangeException> { groupBuy.changeStatus(GroupBuyStatus.RECRUITING) }
    }

    @Test
    fun `모집 중이 아니면 수정할 수 없다`() {
        val groupBuy = groupBuy().apply { changeStatus(GroupBuyStatus.CLOSED) }

        assertFailsWith<GroupBuyNotRecruitingException> { groupBuy.update("새 제목", null, null, null, null) }
    }

    @Test
    fun `최종 가격은 모집 마감 후 한 번만 확정하고 확정 배송비로 나눈다`() {
        val groupBuy = groupBuy()
        assertFailsWith<GroupBuyNotSettleableException> { groupBuy.settle(4000) }

        groupBuy.changeStatus(GroupBuyStatus.CLOSED)
        groupBuy.settle(4000)

        assertEquals(2000, groupBuy.shippingShare(2))
        assertFailsWith<GroupBuyNotSettleableException> { groupBuy.settle(5000) }
    }

    @Test
    fun `개설자가 아니면 예외가 난다`() {
        val groupBuy = groupBuy()

        groupBuy.validateOwner(groupBuy.owner.id)
        assertFailsWith<NotGroupBuyOwnerException> { groupBuy.validateOwner(groupBuy.owner.id + 1) }
    }

    @Test
    fun `최종 가격을 확정하지 않으면 완료할 수 없다`() {
        val groupBuy = groupBuy().apply { changeStatus(GroupBuyStatus.CLOSED) }

        assertFailsWith<GroupBuyNotSettledException> { groupBuy.changeStatus(GroupBuyStatus.PAYMENT_COMPLETED) }
        groupBuy.settle(3000)
        assertFailsWith<InvalidGroupBuyStatusChangeException> { groupBuy.changeStatus(GroupBuyStatus.COMPLETED) }
        groupBuy.changeStatus(GroupBuyStatus.PAYMENT_COMPLETED)
        assertFailsWith<InvalidGroupBuyStatusChangeException> { groupBuy.changeStatus(GroupBuyStatus.COMPLETED) }
        groupBuy.changeStatus(GroupBuyStatus.ORDER_COMPLETED)
        groupBuy.changeStatus(GroupBuyStatus.COMPLETED)
    }

    private fun groupBuy(shippingFee: Int = 3000) = GroupBuy(
        owner = User(email = "owner@test.gsm.hs.kr", name = "owner"),
        title = "공구",
        category = Category.FOOD,
        description = "설명",
        shippingFee = shippingFee,
        deadline = LocalDateTime.now().plusDays(1),
    )
}
