package org.example.mogu.domain.auth.controller

import org.example.mogu.domain.auth.FakeDataGsmClientConfig
import org.example.mogu.domain.auth.client.DataGsmUserInfo
import org.example.mogu.domain.auth.service.TokenService
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.options
import org.springframework.test.web.servlet.post
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Import(FakeDataGsmClientConfig::class)
class AuthControllerTest @Autowired constructor(
    private val mockMvc: MockMvc,
    private val tokenService: TokenService,
) {
    @Test
    fun `로그인 URL은 인증 없이 받을 수 있다`() {
        mockMvc.post("/auth/datagsm") {
            contentType = MediaType.APPLICATION_JSON
            content = """{"nonceHash": "${"a".repeat(64)}"}"""
        }.andExpect {
            status { isOk() }
            jsonPath("$.url") { exists() }
        }
    }

    @Test
    fun `nonceHash가 소문자 hex 64자가 아니면 400 ProblemDetail`() {
        mockMvc.post("/auth/datagsm") {
            contentType = MediaType.APPLICATION_JSON
            content = """{"nonceHash": "NOT-A-HASH"}"""
        }.andExpect {
            status { isBadRequest() }
            content { contentType(MediaType.APPLICATION_PROBLEM_JSON) }
        }
    }

    @Test
    fun `잘못된 로그인 코드로 토큰을 교환하면 401 ProblemDetail`() {
        mockMvc.post("/auth/token") {
            contentType = MediaType.APPLICATION_JSON
            content = """{"code": "wrong", "nonce": "wrong"}"""
        }.andExpect {
            status { isUnauthorized() }
            content { contentType(MediaType.APPLICATION_PROBLEM_JSON) }
        }
    }

    @Test
    fun `발급한 액세스 토큰으로 인증된 API를 호출할 수 있다`() {
        val email = "${UUID.randomUUID()}@gsm.hs.kr"
        val tokens = tokenService.issue(tokenService.signIn(DataGsmUserInfo(email, "ACTIVE")).userId)

        mockMvc.get("/users/me") { header("Authorization", "Bearer ${tokens.accessToken}") }
            .andExpect {
                status { isOk() }
                jsonPath("$.email") { value(email) }
            }
    }

    @Test
    fun `허용한 웹 출처의 CORS 사전 요청을 통과시킨다`() {
        mockMvc.options("/auth/datagsm") {
            header("Origin", "http://localhost:8081")
            header("Access-Control-Request-Method", "POST")
        }.andExpect {
            status { isOk() }
            header { string("Access-Control-Allow-Origin", "http://localhost:8081") }
        }
    }

    @Test
    fun `토큰 없이 인증된 API를 호출하면 401`() {
        mockMvc.get("/users/me").andExpect { status { isUnauthorized() } }
    }

    @Test
    fun `잘못된 리프레시 토큰이면 401 ProblemDetail`() {
        mockMvc.post("/auth/refresh") {
            contentType = MediaType.APPLICATION_JSON
            content = """{"refreshToken": "wrong"}"""
        }.andExpect {
            status { isUnauthorized() }
            content { contentType(MediaType.APPLICATION_PROBLEM_JSON) }
        }
    }
}
