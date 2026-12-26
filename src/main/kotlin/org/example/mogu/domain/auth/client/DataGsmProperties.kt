package org.example.mogu.domain.auth.client

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties("datagsm")
data class DataGsmProperties(
    val clientId: String,
    val clientSecret: String,
    val redirectUri: String,
    val frontendRedirectUris: List<String>,
    val scope: String = "datagsm:account_read datagsm:student_read",
    val authorizeUri: String = "https://oauth.authorization.datagsm.kr/v1/oauth/authorize",
    val tokenUri: String = "https://oauth.authorization.datagsm.kr/v1/oauth/token",
    val userInfoUri: String = "https://oauth.resource.datagsm.kr/userinfo",
) {
    init {
        require(frontendRedirectUris.isNotEmpty()) { "datagsm.frontend-redirect-uris must not be empty" }
    }
}
