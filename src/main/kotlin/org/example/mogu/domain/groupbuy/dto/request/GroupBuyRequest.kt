package org.example.mogu.domain.groupbuy.dto.request

import jakarta.validation.Valid
import jakarta.validation.constraints.AssertTrue
import jakarta.validation.constraints.Future
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotEmpty
import jakarta.validation.constraints.Positive
import jakarta.validation.constraints.PositiveOrZero
import jakarta.validation.constraints.Size
import org.example.mogu.domain.groupbuy.entity.Category
import org.example.mogu.domain.groupbuy.entity.GroupBuyStatus
import java.time.LocalDateTime

data class CreateGroupBuyRequest(
    @field:NotBlank @field:Size(max = 100) val title: String,
    val category: Category,
    @field:NotBlank @field:Size(max = 2000) val description: String,
    @field:PositiveOrZero @field:Max(1_000_000) val shippingFee: Int,
    @field:Future val deadline: LocalDateTime,
    @field:NotEmpty @field:Valid val options: List<OptionRequest>,
)

data class OptionRequest(
    @field:NotBlank @field:Size(max = 100) val name: String,
    @field:Positive @field:Max(10_000_000) val price: Int,
)

data class UpdateGroupBuyRequest(
    @field:Size(min = 1, max = 100) val title: String? = null,
    val category: Category? = null,
    @field:Size(min = 1, max = 2000) val description: String? = null,
    @field:PositiveOrZero @field:Max(1_000_000) val shippingFee: Int? = null,
    @field:Future val deadline: LocalDateTime? = null,
)

data class ChangeStatusRequest(val status: GroupBuyStatus)

data class ChangeSoldOutRequest(val soldOut: Boolean)

data class PricePreviewRequest(
    val groupBuyId: Long,
    @field:NotEmpty @field:Size(max = 20) @field:Valid val items: List<OrderItemRequest>,
) {
    @get:AssertTrue(message = "같은 옵션을 여러 번 담을 수 없습니다.")
    val isOptionIdsUnique: Boolean
        get() = items.map { it.optionId }.toSet().size == items.size
}

data class OrderItemRequest(
    val optionId: Long,
    @field:Positive @field:Max(99) val quantity: Int,
)
