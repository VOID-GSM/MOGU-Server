package org.example.mogu.domain.groupbuy.scheduler

import org.example.mogu.domain.groupbuy.service.GroupBuyService
import org.slf4j.LoggerFactory
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component

@Component
class GroupBuyCloseScheduler(
    private val groupBuyService: GroupBuyService,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    @Scheduled(cron = "0 * * * * *")
    fun closeExpired() {
        val closed = groupBuyService.closeExpired()
        if (closed > 0) log.info("Closed {} expired group buys", closed)
    }
}
