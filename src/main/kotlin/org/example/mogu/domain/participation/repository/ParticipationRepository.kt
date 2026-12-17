package org.example.mogu.domain.participation.repository

import org.example.mogu.domain.participation.entity.Participation
import org.springframework.data.jpa.repository.EntityGraph
import org.springframework.data.jpa.repository.JpaRepository

interface ParticipationRepository : JpaRepository<Participation, Long> {
    @EntityGraph(attributePaths = ["groupBuy"])
    fun findAllByUserIdOrderByIdDesc(userId: Long): List<Participation>
}