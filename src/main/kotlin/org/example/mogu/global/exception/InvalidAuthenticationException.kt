package org.example.mogu.global.exception

import org.springframework.http.HttpStatus

class InvalidAuthenticationException : MoguException(HttpStatus.UNAUTHORIZED, "인증 정보가 올바르지 않습니다.")
