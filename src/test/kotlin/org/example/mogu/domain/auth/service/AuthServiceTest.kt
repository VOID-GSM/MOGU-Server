package org.example.mogu.domain.auth.service

import org.example.mogu.domain.auth.FakeDataGsmClient
import org.example.mogu.domain.auth.FakeDataGsmClientConfig
import org.example.mogu.domain.auth.client.DataGsmPerson
import org.example.mogu.domain.auth.client.DataGsmStudent
import org.example.mogu.domain.auth.client.DataGsmUserInfo
import org.example.mogu.domain.auth.exception.InvalidAuthCodeException
import org.example.mogu.domain.auth.exception.InvalidRedirectUriException
import org.example.mogu.domain.auth.exception.InvalidRefreshTokenException
import org.example.mogu.domain.user.repository.UserRepository
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.util.UriComponentsBuilder
import java.time.LocalDateTime
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@SpringBootTest
@Transactional
@Import(FakeDataGsmClientConfig::class)
class AuthServiceTest @Autowired constructor(
    private val authService: AuthService,
    private val tokenService: TokenService,
    private val authCodeService: AuthCodeService,
    private val fakeDataGsmClient: FakeDataGsmClient,
    private val userRepository: UserRepository,
    private val jwtDecoder: JwtDecoder,
) {
    @Test
    fun `로그인 URL을 만들면 state와 code_challenge가 들어간다`() {
        val params = queryParams(authService.createLoginUrl(null, NONCE_HASH).url)

        assertNotNull(params["state"])
        assertNotNull(params["code_challenge"])
    }

    @Test
    fun `콜백이 성공하면 토큰 대신 일회용 코드를 넘기고 같은 nonce로 교환하면 토큰을 준다`() {
        val email = "${UUID.randomUUID()}@gsm.hs.kr"
        fakeDataGsmClient.userInfo = DataGsmUserInfo(
            email, "ACTIVE", student = DataGsmStudent("홍길동", grade = 2, classNum = 3, number = 7, studentNumber = 2307),
        )

        val redirect = authService.handleCallback("code", newState(), null)

        assertTrue(redirect.startsWith("mogu://login/callback?code="))
        assertTrue("accessToken" !in redirect)
        val user = assertNotNull(userRepository.findByEmail(email))
        assertEquals("홍길동", user.name)
        assertEquals(listOf(2, 3, 7, 2307), listOf(user.grade, user.classNum, user.number, user.studentNumber))

        val tokens = authService.exchangeToken(codeOf(redirect), NONCE)
        assertEquals(user.id.toString(), jwtDecoder.decode(tokens.accessToken).subject)
        assertTrue(tokens.isNewUser)
    }

    @Test
    fun `이미 있는 회원이면 새로 만들지 않고 정보만 갱신한다`() {
        val email = "${UUID.randomUUID()}@gsm.hs.kr"
        fakeDataGsmClient.userInfo = DataGsmUserInfo(
            email, "ACTIVE", student = DataGsmStudent("옛이름", grade = 1, classNum = 1, number = 1, studentNumber = 1101),
        )
        authService.handleCallback("code", newState(), null)
        val userId = assertNotNull(userRepository.findByEmail(email)).id

        fakeDataGsmClient.userInfo = DataGsmUserInfo(email, "ACTIVE", teacher = DataGsmPerson("새이름"))
        val redirect = authService.handleCallback("code", newState(), null)

        assertFalse(authService.exchangeToken(codeOf(redirect), NONCE).isNewUser)
        val user = assertNotNull(userRepository.findByEmail(email))
        assertEquals(userId, user.id)
        assertEquals("새이름", user.name)
        assertEquals(null, user.grade)
    }

    @Test
    fun `다른 nonce로 교환하면 실패하고 그 코드는 다시 쓸 수 없다`() {
        val code = loginCode()

        assertFailsWith<InvalidAuthCodeException> { authService.exchangeToken(code, "other-nonce") }
        assertFailsWith<InvalidAuthCodeException> { authService.exchangeToken(code, NONCE) }
    }

    @Test
    fun `같은 코드는 한 번만 교환할 수 있다`() {
        val code = loginCode()
        authService.exchangeToken(code, NONCE)

        assertFailsWith<InvalidAuthCodeException> { authService.exchangeToken(code, NONCE) }
    }

    @Test
    fun `만료된 코드는 교환할 수 없다`() {
        val code = loginCode()

        assertFailsWith<InvalidAuthCodeException> {
            authCodeService.consume(code, NONCE, LocalDateTime.now().plusMinutes(2))
        }
    }

    @Test
    fun `같은 state로 두 번 콜백하면 두 번째는 실패한다`() {
        fakeDataGsmClient.userInfo = DataGsmUserInfo("${UUID.randomUUID()}@gsm.hs.kr", "ACTIVE")
        val state = newState()
        authService.handleCallback("code", state, null)

        val redirect = authService.handleCallback("code", state, null)

        assertEquals("invalid_state", queryParams(redirect)["error"])
    }

    @Test
    fun `로그인을 거절하거나 비활성 계정이면 프론트로 에러를 넘긴다`() {
        assertEquals("access_denied", queryParams(authService.handleCallback(null, newState(), "access_denied"))["error"])

        fakeDataGsmClient.userInfo = DataGsmUserInfo("${UUID.randomUUID()}@gsm.hs.kr", "PENDING")
        assertEquals("account_not_active", queryParams(authService.handleCallback("code", newState(), null))["error"])
    }

    @Test
    fun `허용 목록의 주소를 고르면 그 주소로 돌아가고 목록에 없으면 거절한다`() {
        val expoGo = "exp://127.0.0.1:8081/--/login/callback"
        fakeDataGsmClient.userInfo = DataGsmUserInfo("${UUID.randomUUID()}@gsm.hs.kr", "ACTIVE")
        val state = queryParams(authService.createLoginUrl(expoGo, NONCE_HASH).url).getValue("state")

        assertTrue(authService.handleCallback("code", state, null).startsWith("$expoGo?code="))
        assertFailsWith<InvalidRedirectUriException> {
            authService.createLoginUrl("https://evil.example/callback", NONCE_HASH)
        }
    }

    @Test
    fun `리프레시하면 새 토큰을 주고 이전 리프레시 토큰은 다시 쓸 수 없다`() {
        val first = issueTokens()

        val second = tokenService.refresh(first.refreshToken)

        assertNotEquals(first.refreshToken, second.refreshToken)
        assertFailsWith<InvalidRefreshTokenException> { tokenService.refresh(first.refreshToken) }
    }

    @Test
    fun `로그아웃하면 그 리프레시 토큰으로 재발급할 수 없다`() {
        val tokens = issueTokens()
        val userId = assertNotNull(jwtDecoder.decode(tokens.accessToken).subject).toLong()

        tokenService.logout(userId, tokens.refreshToken)

        assertFailsWith<InvalidRefreshTokenException> { tokenService.refresh(tokens.refreshToken) }
    }

    private fun issueTokens() =
        tokenService.issue(tokenService.signIn(DataGsmUserInfo("${UUID.randomUUID()}@gsm.hs.kr", "ACTIVE")).userId)

    private fun loginCode(): String {
        fakeDataGsmClient.userInfo = DataGsmUserInfo("${UUID.randomUUID()}@gsm.hs.kr", "ACTIVE")
        return codeOf(authService.handleCallback("code", newState(), null))
    }

    private fun newState(): String = queryParams(authService.createLoginUrl(null, NONCE_HASH).url).getValue("state")

    private fun codeOf(redirect: String): String = queryParams(redirect).getValue("code")

    private fun queryParams(url: String): Map<String, String> =
        UriComponentsBuilder.fromUriString(url).build().queryParams.toSingleValueMap()

    companion object {
        private val NONCE = "0123456789abcdef".repeat(4)
        private val NONCE_HASH = SecureTokens.sha256(NONCE)
    }
}
