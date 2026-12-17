package org.example.mogu.domain.groupbuy.repository

import org.example.mogu.domain.groupbuy.entity.GroupBuy
import org.springframework.data.jpa.repository.JpaRepository

interface GroupBuyRepository : JpaRepository<GroupBuy, Long> {
    fun findAllByOwnerIdOrderByIdDesc(ownerId: Long): List<GroupBuy>
}