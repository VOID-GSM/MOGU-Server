package org.example.mogu.global.exception

import org.springframework.http.HttpStatus

open class MoguException(val status: HttpStatus, message: String) : RuntimeException(message)
