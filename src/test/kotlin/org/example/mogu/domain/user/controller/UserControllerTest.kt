package org.example.mogu.domain.user.controller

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
import org.springframework.test.web.servlet.patch
import org.springframework.test.web.servlet.post
import org.springframework.transaction.annotation.Transactional

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class UserControllerTest @Autowired constructor(
    private val mockMvc: MockMvc,
    private val userRepository: UserRepository,
) {
    @Test
    fun `내 정보를 조회한다`() {
        val me = saveUser()

        mockMvc.get("/users/me") { with(user(me.id.toString())) }
            .andExpect {
                status { isOk() }
                jsonPath("$.email") { value(me.email) }
            }
    }

    @Test
    fun `없는 회원이면 404 ProblemDetail`() {
        mockMvc.get("/users/me") { with(user(Long.MAX_VALUE.toString())) }
            .andExpect {
                status { isNotFound() }
                content { contentType(MediaType.APPLICATION_PROBLEM_JSON) }
            }
    }

    @Test
    fun `인증 이름이 숫자가 아니면 401 ProblemDetail`() {
        mockMvc.get("/users/me") { with(user("not-a-number")) }
            .andExpect {
                status { isUnauthorized() }
                content { contentType(MediaType.APPLICATION_PROBLEM_JSON) }
            }
    }

    @Test
    fun `알림 설정을 부분 변경한다`() {
        val me = saveUser()

        mockMvc.patch("/users/me/notification-settings") {
            with(user(me.id.toString()))
            with(csrf())
            contentType = MediaType.APPLICATION_JSON
            content = """{"subscribedCategories": ["FOOD"]}"""
        }.andExpect {
            status { isOk() }
            jsonPath("$.pushEnabled") { value(true) }
            jsonPath("$.subscribedCategories[0]") { value("FOOD") }
        }
    }

    @Test
    fun `약관 중 하나라도 동의하지 않으면 400 ProblemDetail`() {
        val me = saveUser()

        mockMvc.post("/users/me/terms-agreement") {
            with(user(me.id.toString()))
            contentType = MediaType.APPLICATION_JSON
            content = """{"termsOfService": true, "privacyPolicy": false}"""
        }.andExpect {
            status { isBadRequest() }
            content { contentType(MediaType.APPLICATION_PROBLEM_JSON) }
        }
    }

    @Test
    fun `빈 푸시 토큰이면 400 ProblemDetail`() {
        val me = saveUser()

        mockMvc.post("/users/me/push-tokens") {
            with(user(me.id.toString()))
            with(csrf())
            contentType = MediaType.APPLICATION_JSON
            content = """{"token": ""}"""
        }.andExpect {
            status { isBadRequest() }
            content { contentType(MediaType.APPLICATION_PROBLEM_JSON) }
        }
    }

    @Test
    fun `푸시 토큰을 등록하면 204`() {
        val me = saveUser()

        mockMvc.post("/users/me/push-tokens") {
            with(user(me.id.toString()))
            with(csrf())
            contentType = MediaType.APPLICATION_JSON
            content = """{"token": "token-1"}"""
        }.andExpect {
            status { isNoContent() }
        }
    }

    private fun saveUser(): User = userRepository.save(User(email = "me@test.gsm.hs.kr", name = "me"))
}
