package org.example.mogu.domain.groupbuy.dto.request

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class CreateNoticeRequest(
    @field:NotBlank @field:Size(max = 100) val title: String,
    @field:NotBlank @field:Size(max = 2000) val content: String,
)

data class UpdateNoticeRequest(
    @field:Size(min = 1, max = 100) val title: String? = null,
    @field:Size(min = 1, max = 2000) val content: String? = null,
)
