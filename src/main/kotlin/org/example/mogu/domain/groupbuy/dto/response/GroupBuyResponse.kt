package org.example.mogu.domain.groupbuy.dto.response

import org.example.mogu.domain.groupbuy.entity.Category
import org.example.mogu.domain.groupbuy.entity.GroupBuy
import org.example.mogu.domain.groupbuy.entity.GroupBuyOption
import org.example.mogu.domain.groupbuy.entity.GroupBuyStatus
import java.time.LocalDateTime

data class GroupBuyListResponse(
    val items: List<GroupBuySummaryResponse>,
    val nextCursor: Long?,
)

data class OptionResponse(
    val id: Long,
    val name: String,
    val price: Int,
    val soldOut: Boolean,
) {
    companion object {
        fun from(option: GroupBuyOption) = OptionResponse(option.id, option.name, option.price, option.soldOut)
    }
}

data class GroupBuyDetailResponse(
    val id: Long,
    val ownerId: Long,
    val ownerName: String,
    val title: String,
    val category: Category,
    val description: String,
    val status: GroupBuyStatus,
    val deadline: LocalDateTime,
    val shippingFee: Int,
    val finalShippingFee: Int?,
    val participantCount: Int,
    val expectedShippingShare: Int,
    val maxShippingShare: Int,
    val favorited: Boolean,
    val options: List<OptionResponse>,
) {
    companion object {
        fun of(groupBuy: GroupBuy, participantCount: Int, joined: Boolean, favorited: Boolean) = GroupBuyDetailResponse(
            id = groupBuy.id,
            ownerId = groupBuy.owner.id,
            ownerName = groupBuy.owner.name,
            title = groupBuy.title,
            category = groupBuy.category,
            description = groupBuy.description,
            status = groupBuy.status,
            deadline = groupBuy.deadline,
            shippingFee = groupBuy.shippingFee,
            finalShippingFee = groupBuy.finalShippingFee,
            participantCount = participantCount,
            expectedShippingShare = groupBuy.expectedShippingShare(participantCount, joined),
            maxShippingShare = groupBuy.maxShippingShare(participantCount),
            favorited = favorited,
            options = groupBuy.options.map(OptionResponse::from),
        )
    }
}

data class PricePreviewResponse(
    val itemsAmount: Long,
    val shippingShare: Int,
    val expectedAmount: Long,
    val maxShippingShare: Int,
    val maxAmount: Long,
)

data class CreateGroupBuyResponse(val id: Long)
