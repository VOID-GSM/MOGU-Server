package org.example.mogu.domain.auth.client

import org.example.mogu.domain.auth.service.SecureTokens
import org.junit.jupiter.api.Test
import org.springframework.web.util.UriComponentsBuilder
import tools.jackson.databind.json.JsonMapper
import kotlin.test.assertEquals

class RestDataGsmClientTest {
    private val properties = DataGsmProperties(
        clientId = "client-id",
        clientSecret = "secret",
        redirectUri = "http://localhost:8080/auth/datagsm/callback",
        frontendRedirectUris = listOf("mogu://login/callback"),
    )

    @Test
    fun `로그인 URL에 DataGSM이 요구하는 파라미터를 모두 담는다`() {
        val url = RestDataGsmClient(properties, JsonMapper.builder().build()).authorizeUrl("state-1", "challenge-1")

        val params = UriComponentsBuilder.fromUriString(url).build().queryParams.toSingleValueMap()
        assertEquals("client-id", params["client_id"])
        assertEquals("code", params["response_type"])
        assertEquals("datagsm:account_read%20datagsm:student_read", params["scope"])
        assertEquals("state-1", params["state"])
        assertEquals("challenge-1", params["code_challenge"])
        assertEquals("S256", params["code_challenge_method"])
    }

    @Test
    fun `code_challenge는 RFC 7636 예시와 같은 값을 만든다`() {
        assertEquals(
            "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM",
            SecureTokens.codeChallenge("dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"),
        )
    }
}
