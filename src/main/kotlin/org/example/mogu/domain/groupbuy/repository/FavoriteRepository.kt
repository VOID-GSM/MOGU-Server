package org.example.mogu.domain.groupbuy.repository

import org.example.mogu.domain.groupbuy.entity.Favorite
import org.springframework.data.jpa.repository.EntityGraph
import org.springframework.data.jpa.repository.JpaRepository

interface FavoriteRepository : JpaRepository<Favorite, Long> {
    @EntityGraph(attributePaths = ["groupBuy"])
    fun findAllByUserIdOrderByIdDesc(userId: Long): List<Favorite>

    fun existsByUserIdAndGroupBuyId(userId: Long, groupBuyId: Long): Boolean

    fun deleteByUserIdAndGroupBuyId(userId: Long, groupBuyId: Long)
}