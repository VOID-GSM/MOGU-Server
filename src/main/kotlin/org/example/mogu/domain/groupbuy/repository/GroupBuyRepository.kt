package org.example.mogu.domain.groupbuy.repository

import jakarta.persistence.LockModeType
import org.example.mogu.domain.groupbuy.entity.Category
import org.example.mogu.domain.groupbuy.entity.GroupBuy
import org.example.mogu.domain.groupbuy.entity.GroupBuyStatus
import org.example.mogu.domain.groupbuy.exception.GroupBuyNotFoundException
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.findByIdOrNull
import org.springframework.data.repository.query.Param
import java.time.LocalDateTime

interface GroupBuyRepository : JpaRepository<GroupBuy, Long> {
    fun findAllByOwnerIdOrderByIdDesc(ownerId: Long): List<GroupBuy>

    @Query(
        """
        select g from GroupBuy g
        where (:category is null or g.category = :category)
          and (:status is null or g.status = :status)
          and (:cursor is null or g.id < :cursor)
        order by g.id desc
        """
    )
    fun findPage(
        @Param("category") category: Category?,
        @Param("status") status: GroupBuyStatus?,
        @Param("cursor") cursor: Long?,
        pageable: Pageable,
    ): List<GroupBuy>

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select g from GroupBuy g where g.id = :id")
    fun findByIdForUpdate(@Param("id") id: Long): GroupBuy?

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(
        """
        update GroupBuy g
        set g.status = org.example.mogu.domain.groupbuy.entity.GroupBuyStatus.CLOSED
        where g.status = org.example.mogu.domain.groupbuy.entity.GroupBuyStatus.RECRUITING
          and g.deadline <= :now
        """
    )
    fun closeExpired(@Param("now") now: LocalDateTime): Int
}

fun GroupBuyRepository.getGroupBuy(id: Long): GroupBuy =
    findByIdOrNull(id) ?: throw GroupBuyNotFoundException()

fun GroupBuyRepository.getGroupBuyForUpdate(id: Long): GroupBuy =
    findByIdForUpdate(id) ?: throw GroupBuyNotFoundException()

fun GroupBuyRepository.getOwnedGroupBuy(id: Long, userId: Long): GroupBuy =
    getGroupBuy(id).also { it.validateOwner(userId) }

fun GroupBuyRepository.getOwnedGroupBuyForUpdate(id: Long, userId: Long): GroupBuy =
    getGroupBuyForUpdate(id).also { it.validateOwner(userId) }
