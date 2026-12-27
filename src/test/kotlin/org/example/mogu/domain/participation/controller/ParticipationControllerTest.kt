package org.example.mogu.domain.participation.controller

import org.example.mogu.domain.groupbuy.entity.Category
import org.example.mogu.domain.groupbuy.entity.GroupBuy
import org.example.mogu.domain.groupbuy.repository.GroupBuyRepository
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
class ParticipationControllerTest @Autowired constructor(
    private val mockMvc: MockMvc,
    private val userRepository: UserRepository,
    private val groupBuyRepository: GroupBuyRepository,
) {
    @Test
    fun `참여하면 201과 참여 ID를 준다`() {
        val groupBuy = saveGroupBuy(saveUser("owner"))
        val optionId = groupBuy.options.first().id

        mockMvc.post("/group-buys/${groupBuy.id}/participations") {
            with(user(saveUser("user").id.toString()))
            with(csrf())
            contentType = MediaType.APPLICATION_JSON
            content = """{"items": [{"optionId": $optionId, "quantity": 2}]}"""
        }.andExpect {
            status { isCreated() }
            jsonPath("$.id") { exists() }
        }
    }

    @Test
    fun `같은 옵션을 두 번 담으면 400 ProblemDetail`() {
        val groupBuy = saveGroupBuy(saveUser("owner"))
        val optionId = groupBuy.options.first().id

        mockMvc.post("/group-buys/${groupBuy.id}/participations") {
            with(user(saveUser("user").id.toString()))
            with(csrf())
            contentType = MediaType.APPLICATION_JSON
            content = """{"items": [{"optionId": $optionId, "quantity": 1}, {"optionId": $optionId, "quantity": 2}]}"""
        }.andExpect {
            status { isBadRequest() }
            content { contentType(MediaType.APPLICATION_PROBLEM_JSON) }
        }
    }

    @Test
    fun `참여하지 않은 공구의 내 참여를 조회하면 404 ProblemDetail`() {
        val groupBuy = saveGroupBuy(saveUser("owner"))

        mockMvc.get("/group-buys/${groupBuy.id}/participations/me") { with(user(saveUser("other").id.toString())) }
            .andExpect {
                status { isNotFound() }
                content { contentType(MediaType.APPLICATION_PROBLEM_JSON) }
            }
    }

    private fun saveUser(key: String): User =
        userRepository.save(User(email = "$key@test.gsm.hs.kr", name = key))

    private fun saveGroupBuy(owner: User): GroupBuy {
        val groupBuy = GroupBuy(owner, "공구", Category.FOOD, "설명", 3000, LocalDateTime.now().plusDays(1))
        groupBuy.addOption("과자", 1000)
        return groupBuyRepository.save(groupBuy)
    }
}
