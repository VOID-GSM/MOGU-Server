package org.example.mogu.domain.user.exception

import org.example.mogu.global.exception.MoguException
import org.springframework.http.HttpStatus

class UserNotFoundException : MoguException(HttpStatus.NOT_FOUND, "사용자를 찾을 수 없습니다.")
