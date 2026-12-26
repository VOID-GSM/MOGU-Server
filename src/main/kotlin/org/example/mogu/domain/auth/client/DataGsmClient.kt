package org.example.mogu.domain.auth.client

import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.fasterxml.jackson.annotation.JsonProperty

interface DataGsmClient {
    fun authorizeUrl(state: String, codeChallenge: String): String

    fun exchangeCode(code: String, codeVerifier: String): DataGsmToken

    fun getUserInfo(accessToken: String): DataGsmUserInfo
}

@JsonIgnoreProperties(ignoreUnknown = true)
data class DataGsmToken(
    @JsonProperty("access_token") val accessToken: String,
)

@JsonIgnoreProperties(ignoreUnknown = true)
data class DataGsmUserInfo(
    val email: String,
    val status: String,
    val student: DataGsmStudent? = null,
    val teacher: DataGsmPerson? = null,
) {
    val isActive: Boolean get() = status == "ACTIVE"

    val displayName: String get() = student?.name ?: teacher?.name ?: email.substringBefore('@')
}

@JsonIgnoreProperties(ignoreUnknown = true)
data class DataGsmStudent(
    val name: String,
    val grade: Int? = null,
    val classNum: Int? = null,
    val number: Int? = null,
    val studentNumber: Int? = null,
)

@JsonIgnoreProperties(ignoreUnknown = true)
data class DataGsmPerson(val name: String)
