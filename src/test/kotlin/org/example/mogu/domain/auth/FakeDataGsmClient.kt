package org.example.mogu.domain.auth

import org.example.mogu.domain.auth.client.DataGsmClient
import org.example.mogu.domain.auth.client.DataGsmToken
import org.example.mogu.domain.auth.client.DataGsmUserInfo
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Primary

class FakeDataGsmClient : DataGsmClient {
    var userInfo = DataGsmUserInfo(email = "student@gsm.hs.kr", status = "ACTIVE")

    override fun authorizeUrl(state: String, codeChallenge: String): String =
        "https://datagsm.test/authorize?client_id=test-client&state=$state&code_challenge=$codeChallenge"

    override fun exchangeCode(code: String, codeVerifier: String) = DataGsmToken("datagsm-access-token")

    override fun getUserInfo(accessToken: String) = userInfo
}

@TestConfiguration
class FakeDataGsmClientConfig {
    @Bean
    @Primary
    fun fakeDataGsmClient() = FakeDataGsmClient()
}
