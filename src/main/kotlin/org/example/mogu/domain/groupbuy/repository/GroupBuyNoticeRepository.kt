package org.example.mogu.domain.groupbuy.repository

import org.example.mogu.domain.groupbuy.entity.GroupBuyNotice
import org.springframework.data.jpa.repository.JpaRepository

interface GroupBuyNoticeRepository : JpaRepository<GroupBuyNotice, Long> {
    fun findAllByGroupBuyIdOrderByIdDesc(groupBuyId: Long): List<GroupBuyNotice>

    fun findByIdAndGroupBuyId(id: Long, groupBuyId: Long): GroupBuyNotice?
}
