package org.example.mogu.domain.auth.client

import org.example.mogu.domain.auth.exception.DataGsmLoginFailedException
import org.springframework.http.MediaType
import org.springframework.http.client.SimpleClientHttpRequestFactory
import org.springframework.stereotype.Component
import org.springframework.util.LinkedMultiValueMap
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestClientException
import org.springframework.web.util.UriComponentsBuilder
import tools.jackson.core.JacksonException
import tools.jackson.databind.json.JsonMapper
import java.time.Duration

@Component
class RestDataGsmClient(
    private val properties: DataGsmProperties,
    private val jsonMapper: JsonMapper,
) : DataGsmClient {
    private val restClient = RestClient.builder()
        .requestFactory(
            SimpleClientHttpRequestFactory().apply {
                setConnectTimeout(Duration.ofSeconds(3))
                setReadTimeout(Duration.ofSeconds(5))
            },
        )
        .build()

    override fun authorizeUrl(state: String, codeChallenge: String): String =
        UriComponentsBuilder.fromUriString(properties.authorizeUri)
            .queryParam("client_id", properties.clientId)
            .queryParam("redirect_uri", properties.redirectUri)
            .queryParam("response_type", "code")
            .queryParam("scope", properties.scope)
            .queryParam("state", state)
            .queryParam("code_challenge", codeChallenge)
            .queryParam("code_challenge_method", "S256")
            .encode()
            .toUriString()

    override fun exchangeCode(code: String, codeVerifier: String): DataGsmToken {
        val form = LinkedMultiValueMap<String, String>().apply {
            add("grant_type", "authorization_code")
            add("code", code)
            add("client_id", properties.clientId)
            add("client_secret", properties.clientSecret)
            add("redirect_uri", properties.redirectUri)
            add("code_verifier", codeVerifier)
        }
        return call(DataGsmToken::class.java) {
            restClient.post()
                .uri(properties.tokenUri)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .body(String::class.java)
        }
    }

    override fun getUserInfo(accessToken: String): DataGsmUserInfo =
        call(DataGsmUserInfo::class.java) {
            restClient.get()
                .uri(properties.userInfoUri)
                .headers { it.setBearerAuth(accessToken) }
                .retrieve()
                .body(String::class.java)
        }

    private fun <T> call(type: Class<T>, request: () -> String?): T =
        try {
            jsonMapper.readValue(request() ?: throw DataGsmLoginFailedException(), type)
        } catch (e: RestClientException) {
            throw DataGsmLoginFailedException(e)
        } catch (e: JacksonException) {
            throw DataGsmLoginFailedException(e)
        }
}
