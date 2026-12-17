package org.example.mogu.domain.groupbuy.dto.request

import jakarta.validation.constraints.PositiveOrZero

data class SettlementRequest(
    @field:PositiveOrZero val finalShippingFee: Int,
)