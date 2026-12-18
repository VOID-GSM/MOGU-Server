package org.example.mogu.domain.participation.repository

import org.example.mogu.domain.participation.entity.Participation
import org.example.mogu.domain.participation.exception.ParticipationNotFoundException
import org.springframework.data.jpa.repository.EntityGraph
import org.springframework.data.jpa.repository.JpaRepository

interface ParticipationRepository : JpaRepository<Participation, Long> {
    @EntityGraph(attributePaths = ["groupBuy"])
    fun findAllByUserIdOrderByIdDesc(userId: Long): List<Participation>

    fun countByGroupBuyId(groupBuyId: Long): Long

    fun existsByUserIdAndGroupBuyId(userId: Long, groupBuyId: Long): Boolean

    @EntityGraph(attributePaths = ["user", "items", "items.option"])
    fun findAllByGroupBuyIdOrderById(groupBuyId: Long): List<Participation>

    @EntityGraph(attributePaths = ["items", "items.option", "pickupSlot"])
    fun findByUserIdAndGroupBuyId(userId: Long, groupBuyId: Long): Participation?
}

fun ParticipationRepository.getMyParticipation(userId: Long, groupBuyId: Long): Participation =
    findByUserIdAndGroupBuyId(userId, groupBuyId) ?: throw ParticipationNotFoundException()