package org.example.mogu.domain.groupbuy.dto.request

import jakarta.validation.constraints.AssertTrue
import jakarta.validation.constraints.Future
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import java.time.LocalDateTime

data class PickupSlotRequest(
    @field:Future val startAt: LocalDateTime,
    val endAt: LocalDateTime,
    @field:NotBlank @field:Size(max = 100) val location: String,
) {
    @get:AssertTrue(message = "수령 종료 시각은 시작 시각보다 늦어야 합니다.")
    val isEndAfterStart: Boolean
        get() = endAt.isAfter(startAt)
}
