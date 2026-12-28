package org.example.mogu.domain.participation.controller

import org.example.mogu.global.exception.MoguException
import org.springframework.core.Ordered
import org.springframework.core.annotation.Order
import org.springframework.dao.PessimisticLockingFailureException
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.HttpStatusCode
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.context.request.WebRequest
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler

@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice(assignableTypes = [OwnerParticipationController::class])
class OwnerParticipationExceptionHandler : ResponseEntityExceptionHandler() {
    @ExceptionHandler(MoguException::class)
    fun handle(e: MoguException): ResponseEntity<OwnerParticipationError> =
        ResponseEntity.status(e.status).body(OwnerParticipationError(e.status.name, e.message.orEmpty()))

    @ExceptionHandler(PessimisticLockingFailureException::class)
    fun handleLockFailure(): ResponseEntity<OwnerParticipationError> =
        ResponseEntity.status(HttpStatus.CONFLICT)
            .body(OwnerParticipationError("CONFLICT", "다른 요청을 처리하고 있습니다. 잠시 후 다시 시도해 주세요."))

    override fun handleExceptionInternal(
        ex: Exception,
        body: Any?,
        headers: HttpHeaders,
        statusCode: HttpStatusCode,
        request: WebRequest,
    ): ResponseEntity<Any>? {
        val response = if (statusCode == HttpStatus.BAD_REQUEST) {
            OwnerParticipationError("BAD_REQUEST", "요청 값이 올바르지 않습니다.")
        } else {
            body
        }
        return super.handleExceptionInternal(ex, response, headers, statusCode, request)
    }
}

data class OwnerParticipationError(val code: String, val message: String)
