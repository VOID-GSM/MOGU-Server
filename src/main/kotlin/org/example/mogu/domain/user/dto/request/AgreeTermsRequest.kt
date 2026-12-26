package org.example.mogu.domain.user.dto.request

import jakarta.validation.constraints.AssertTrue

data class AgreeTermsRequest(
    @field:AssertTrue(message = "서비스 이용약관에 동의해야 합니다.") val termsOfService: Boolean,
    @field:AssertTrue(message = "개인정보 처리방침에 동의해야 합니다.") val privacyPolicy: Boolean,
)
