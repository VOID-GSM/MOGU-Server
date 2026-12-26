package org.example.mogu.domain.groupbuy.repository

import org.example.mogu.domain.groupbuy.entity.Favorite
import org.springframework.data.jpa.repository.EntityGraph
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface FavoriteRepository : JpaRepository<Favorite, Long> {
    @EntityGraph(attributePaths = ["groupBuy"])
    fun findAllByUserIdOrderByIdDesc(userId: Long): List<Favorite>

    fun existsByUserIdAndGroupBuyId(userId: Long, groupBuyId: Long): Boolean

    @Modifying
    @Query(
        value = "INSERT INTO favorite (user_id, group_buy_id) VALUES (:userId, :groupBuyId) AS new " +
                "ON DUPLICATE KEY UPDATE group_buy_id = new.group_buy_id",
        nativeQuery = true,
    )
    fun upsert(@Param("userId") userId: Long, @Param("groupBuyId") groupBuyId: Long)

    @Modifying
    @Query("delete from Favorite f where f.user.id = :userId and f.groupBuy.id = :groupBuyId")
    fun deleteByUserIdAndGroupBuyId(@Param("userId") userId: Long, @Param("groupBuyId") groupBuyId: Long)
}
