package org.example.mogu.domain.groupbuy.dto.request

import jakarta.validation.constraints.Max
import jakarta.validation.constraints.PositiveOrZero

data class SettlementRequest(
    @field:PositiveOrZero @field:Max(1_000_000) val finalShippingFee: Int,
)
