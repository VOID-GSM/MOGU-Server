package org.example.mogu.domain.auth.service

import org.example.mogu.domain.auth.client.DataGsmClient
import org.example.mogu.domain.auth.client.DataGsmProperties
import org.example.mogu.domain.auth.dto.response.LoginUrlResponse
import org.example.mogu.domain.auth.dto.response.TokenExchangeResponse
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
    private val authCodeService: AuthCodeService,
    private val tokenService: TokenService,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    fun createLoginUrl(redirectUri: String?, nonceHash: String): LoginUrlResponse {
        val target = redirectUri ?: dataGsmProperties.frontendRedirectUris.first()
        if (target !in dataGsmProperties.frontendRedirectUris) throw InvalidRedirectUriException()

        val state = SecureTokens.random()
        val codeVerifier = SecureTokens.random(48)
        loginStateService.create(state, codeVerifier, target, nonceHash)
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

            val user = tokenService.signIn(userInfo)
            redirect(redirectUri, "code" to authCodeService.create(user, loginState.nonceHash))
        } catch (e: DataGsmAccountNotActiveException) {
            redirect(redirectUri, "error" to "account_not_active")
        } catch (e: DataGsmLoginFailedException) {
            log.warn("DataGSM login failed", e)
            redirect(redirectUri, "error" to "login_failed")
        }
    }

    fun exchangeToken(code: String, nonce: String): TokenExchangeResponse {
        val user = authCodeService.consume(code, nonce)
        val tokens = tokenService.issue(user.userId)
        return TokenExchangeResponse(tokens.accessToken, tokens.refreshToken, tokens.accessTokenExpiresIn, user.isNewUser)
    }

    private fun consumeOrNull(state: String): LoginState? =
        try {
            loginStateService.consume(state)
        } catch (e: InvalidLoginStateException) {
            null
        }

    private fun redirect(baseUri: String, vararg params: Pair<String, String>): String {
        val builder = UriComponentsBuilder.fromUriString(baseUri)
        params.forEach { (key, value) -> builder.queryParam(key, value) }
        return builder.encode().build().toUriString()
    }
}
