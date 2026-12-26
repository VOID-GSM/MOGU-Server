package org.example.mogu.domain.groupbuy.dto.response

import org.example.mogu.domain.groupbuy.entity.PickupSlot
import java.time.LocalDateTime

data class PickupSlotResponse(
    val id: Long,
    val startAt: LocalDateTime,
    val endAt: LocalDateTime,
    val location: String,
) {
    companion object {
        fun from(slot: PickupSlot) = PickupSlotResponse(slot.id, slot.startAt, slot.endAt, slot.location)
    }
}
