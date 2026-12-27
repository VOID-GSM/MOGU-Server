package org.example.mogu.domain.groupbuy.controller

import jakarta.validation.Valid
import org.example.mogu.domain.groupbuy.dto.request.SettlementRequest
import org.example.mogu.domain.groupbuy.service.GroupBuyOrderService
import org.example.mogu.global.security.userId
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/group-buys/{groupBuyId}")
class GroupBuyOrderController(private val groupBuyOrderService: GroupBuyOrderService) {
    @GetMapping("/order-summary")
    fun getOrderSummary(auth: Authentication, @PathVariable groupBuyId: Long) =
        groupBuyOrderService.getOrderSummary(auth.userId(), groupBuyId)

    @PostMapping("/settlements")
    fun settle(
        auth: Authentication,
        @PathVariable groupBuyId: Long,
        @Valid @RequestBody request: SettlementRequest,
    ) = groupBuyOrderService.settle(auth.userId(), groupBuyId, request)
}
