package org.example.mogu.domain.groupbuy.repository

import org.example.mogu.domain.groupbuy.entity.PickupSlot
import org.springframework.data.jpa.repository.JpaRepository

interface PickupSlotRepository : JpaRepository<PickupSlot, Long> {
    fun findAllByGroupBuyIdOrderByStartAt(groupBuyId: Long): List<PickupSlot>

    fun findByIdAndGroupBuyId(id: Long, groupBuyId: Long): PickupSlot?
}
