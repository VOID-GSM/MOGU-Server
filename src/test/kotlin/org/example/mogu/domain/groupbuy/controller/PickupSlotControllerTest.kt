package org.example.mogu.domain.groupbuy.controller

import org.example.mogu.domain.groupbuy.entity.Category
import org.example.mogu.domain.groupbuy.entity.GroupBuy
import org.example.mogu.domain.groupbuy.repository.GroupBuyRepository
import org.example.mogu.domain.participation.entity.Participation
import org.example.mogu.domain.participation.repository.ParticipationRepository
import org.example.mogu.domain.user.entity.User
import org.example.mogu.domain.user.repository.UserRepository
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.http.MediaType
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class PickupSlotControllerTest @Autowired constructor(
    private val mockMvc: MockMvc,
    private val userRepository: UserRepository,
    private val groupBuyRepository: GroupBuyRepository,
    private val participationRepository: ParticipationRepository,
) {
    @Test
    fun `종료 시각이 시작보다 빠르면 400 ProblemDetail`() {
        val owner = saveUser("owner")
        val groupBuy = saveGroupBuy(owner)
        val start = LocalDateTime.now().plusDays(2).withNano(0)

        mockMvc.post("/group-buys/${groupBuy.id}/pickup-slots") {
            with(user(owner.id.toString()))
            with(csrf())
            contentType = MediaType.APPLICATION_JSON
            content = """{"startAt": "$start", "endAt": "${start.minusHours(1)}", "location": "기숙사 1층"}"""
        }.andExpect {
            status { isBadRequest() }
            content { contentType(MediaType.APPLICATION_PROBLEM_JSON) }
        }
    }

    @Test
    fun `참여자는 수령 시간대를 보고 참여하지 않은 회원은 403`() {
        val groupBuy = saveGroupBuy(saveUser("owner"))
        val participant = saveUser("participant")
        participationRepository.save(Participation(participant, groupBuy))

        mockMvc.get("/group-buys/${groupBuy.id}/pickup-slots") { with(user(participant.id.toString())) }
            .andExpect { status { isOk() } }

        mockMvc.get("/group-buys/${groupBuy.id}/pickup-slots") { with(user(saveUser("other").id.toString())) }
            .andExpect {
                status { isForbidden() }
                content { contentType(MediaType.APPLICATION_PROBLEM_JSON) }
            }
    }

    private fun saveUser(key: String): User =
        userRepository.save(User(email = "$key@test.gsm.hs.kr", name = key))

    private fun saveGroupBuy(owner: User): GroupBuy =
        groupBuyRepository.save(GroupBuy(owner, "공구", Category.FOOD, "설명", 3000, LocalDateTime.now().plusDays(1)))
}
