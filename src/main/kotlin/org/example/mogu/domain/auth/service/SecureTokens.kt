package org.example.mogu.domain.auth.service

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

object SecureTokens {
    private val random = SecureRandom()
    private val encoder = Base64.getUrlEncoder().withoutPadding()

    fun random(byteCount: Int = 32): String = ByteArray(byteCount).also(random::nextBytes).let(encoder::encodeToString)

    fun sha256(value: String): String =
        MessageDigest.getInstance("SHA-256").digest(value.toByteArray()).joinToString("") { "%02x".format(it) }

    fun codeChallenge(codeVerifier: String): String =
        encoder.encodeToString(MessageDigest.getInstance("SHA-256").digest(codeVerifier.toByteArray(Charsets.US_ASCII)))
}
