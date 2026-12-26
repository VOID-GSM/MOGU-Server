package org.example.mogu.domain.groupbuy.dto.response

import org.example.mogu.domain.groupbuy.entity.Category
import org.example.mogu.domain.groupbuy.entity.GroupBuy
import org.example.mogu.domain.groupbuy.entity.GroupBuyStatus
import java.time.LocalDateTime

data class GroupBuySummaryResponse(
    val id: Long,
    val title: String,
    val category: Category,
    val status: GroupBuyStatus,
    val deadline: LocalDateTime,
    val createdAt: LocalDateTime,
) {
    companion object {
        fun from(groupBuy: GroupBuy) = GroupBuySummaryResponse(
            groupBuy.id, groupBuy.title, groupBuy.category, groupBuy.status, groupBuy.deadline, groupBuy.createdAt,
        )
    }
}
