package org.example.mogu.global.exception

import org.springframework.dao.PessimisticLockingFailureException
import org.springframework.http.HttpStatus
import org.springframework.http.ProblemDetail
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler

@RestControllerAdvice
class GlobalExceptionHandler : ResponseEntityExceptionHandler() {
    @ExceptionHandler(MoguException::class)
    fun handle(e: MoguException): ProblemDetail = ProblemDetail.forStatusAndDetail(e.status, e.message)

    @ExceptionHandler(PessimisticLockingFailureException::class)
    fun handleLockFailure(e: PessimisticLockingFailureException): ProblemDetail =
        ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "다른 요청을 처리하고 있습니다. 잠시 후 다시 시도해 주세요.")
}
