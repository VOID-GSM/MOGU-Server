package org.example.mogu.global.exception

import org.springframework.http.ProblemDetail
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice

@RestControllerAdvice
class GlobalExceptionHandler {
    @ExceptionHandler(MoguException::class)
    fun handle(e: MoguException): ProblemDetail = ProblemDetail.forStatusAndDetail(e.status, e.message)
}