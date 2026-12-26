package org.example.mogu.domain.auth.scheduler

import org.example.mogu.domain.auth.service.AuthCodeService
import org.example.mogu.domain.auth.service.LoginStateService
import org.example.mogu.domain.auth.service.TokenService
import org.slf4j.LoggerFactory
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component

@Component
class AuthCleanupScheduler(
    private val loginStateService: LoginStateService,
    private val tokenService: TokenService,
    private val authCodeService: AuthCodeService,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    @Scheduled(cron = "0 0 4 * * *")
    fun deleteExpired() {
        val states = loginStateService.deleteExpired()
        val codes = authCodeService.deleteExpired()
        val tokens = tokenService.deleteExpired()
        log.info("Deleted {} login states, {} auth codes and {} refresh tokens", states, codes, tokens)
    }
}
