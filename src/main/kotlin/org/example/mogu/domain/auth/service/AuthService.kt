package org.example.mogu.domain.auth.service

import org.example.mogu.domain.auth.client.DataGsmClient
import org.example.mogu.domain.auth.client.DataGsmProperties
import org.example.mogu.domain.auth.dto.response.LoginUrlResponse
import org.example.mogu.domain.auth.entity.LoginState
import org.example.mogu.domain.auth.exception.DataGsmAccountNotActiveException
import org.example.mogu.domain.auth.exception.DataGsmLoginFailedException
import org.example.mogu.domain.auth.exception.InvalidLoginStateException
import org.example.mogu.domain.auth.exception.InvalidRedirectUriException
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.web.util.UriComponentsBuilder

@Service
class AuthService(
    private val dataGsmClient: DataGsmClient,
    private val dataGsmProperties: DataGsmProperties,
    private val loginStateService: LoginStateService,
    private val tokenService: TokenService,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    fun createLoginUrl(redirectUri: String?): LoginUrlResponse {
        val target = redirectUri ?: dataGsmProperties.frontendRedirectUris.first()
        if (target !in dataGsmProperties.frontendRedirectUris) throw InvalidRedirectUriException()

        val state = SecureTokens.random()
        val codeVerifier = SecureTokens.random(48)
        loginStateService.create(state, codeVerifier, target)
        return LoginUrlResponse(dataGsmClient.authorizeUrl(state, SecureTokens.codeChallenge(codeVerifier)))
    }

    fun handleCallback(code: String?, state: String?, error: String?): String {
        val loginState = state?.let(::consumeOrNull)
        val redirectUri = loginState?.redirectUri ?: dataGsmProperties.frontendRedirectUris.first()

        if (error != null) {
            return redirect(redirectUri, "error" to if (error == "access_denied") "access_denied" else "login_failed")
        }
        if (loginState == null) return redirect(redirectUri, "error" to "invalid_state")
        if (code.isNullOrBlank()) return redirect(redirectUri, "error" to "invalid_request")

        return try {
            val dataGsmToken = dataGsmClient.exchangeCode(code, loginState.codeVerifier)
            val userInfo = dataGsmClient.getUserInfo(dataGsmToken.accessToken)
            if (!userInfo.isActive) throw DataGsmAccountNotActiveException()

            val result = tokenService.signIn(userInfo)
            redirect(
                redirectUri,
                "accessToken" to result.tokens.accessToken,
                "refreshToken" to result.tokens.refreshToken,
                "expiresIn" to result.tokens.accessTokenExpiresIn.toString(),
                "isNewUser" to result.isNewUser.toString(),
                fragment = true,
            )
        } catch (e: DataGsmAccountNotActiveException) {
            redirect(redirectUri, "error" to "account_not_active")
        } catch (e: DataGsmLoginFailedException) {
            log.warn("DataGSM login failed", e)
            redirect(redirectUri, "error" to "login_failed")
        }
    }

    private fun consumeOrNull(state: String): LoginState? =
        try {
            loginStateService.consume(state)
        } catch (e: InvalidLoginStateException) {
            null
        }

    private fun redirect(baseUri: String, vararg params: Pair<String, String>, fragment: Boolean = false): String {
        val builder = UriComponentsBuilder.fromUriString(baseUri)
        if (fragment) {
            val encoded = UriComponentsBuilder.newInstance()
                .apply { params.forEach { (key, value) -> queryParam(key, value) } }
                .encode()
                .build()
                .query
            return builder.fragment(encoded).build().toUriString()
        }
        params.forEach { (key, value) -> builder.queryParam(key, value) }
        return builder.encode().build().toUriString()
    }
}