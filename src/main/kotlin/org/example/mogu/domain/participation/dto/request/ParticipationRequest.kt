package org.example.mogu.domain.participation.dto.request

import jakarta.validation.Valid
import jakarta.validation.constraints.AssertTrue
import jakarta.validation.constraints.NotEmpty
import jakarta.validation.constraints.Size
import org.example.mogu.domain.groupbuy.dto.request.OrderItemRequest

data class ParticipationItemsRequest(
    @field:NotEmpty @field:Size(max = 20) @field:Valid val items: List<OrderItemRequest>,
) {
    @get:AssertTrue(message = "같은 옵션을 여러 번 담을 수 없습니다.")
    val isOptionIdsUnique: Boolean
        get() = items.map { it.optionId }.toSet().size == items.size
}

data class SelectPickupSlotRequest(val pickupSlotId: Long)
