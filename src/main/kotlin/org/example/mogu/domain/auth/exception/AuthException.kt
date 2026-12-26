package org.example.mogu.domain.auth.exception

import org.example.mogu.global.exception.MoguException
import org.springframework.http.HttpStatus

class InvalidLoginStateException : MoguException(HttpStatus.BAD_REQUEST, "로그인 요청이 만료되었거나 올바르지 않습니다. 다시 로그인해 주세요.")
class DataGsmLoginFailedException(cause: Throwable? = null) :
    MoguException(HttpStatus.BAD_GATEWAY, "DataGSM 로그인에 실패했습니다. 잠시 후 다시 시도해 주세요.") {
    init {
        cause?.let { initCause(it) }
    }
}
class InvalidRedirectUriException : MoguException(HttpStatus.BAD_REQUEST, "허용되지 않은 리다이렉트 주소입니다.")
class DataGsmAccountNotActiveException : MoguException(HttpStatus.FORBIDDEN, "DataGSM 계정이 아직 활성화되지 않았습니다.")
class InvalidAuthCodeException : MoguException(HttpStatus.UNAUTHORIZED, "로그인 코드가 만료되었거나 올바르지 않습니다. 다시 로그인해 주세요.")
class InvalidRefreshTokenException : MoguException(HttpStatus.UNAUTHORIZED, "리프레시 토큰이 만료되었거나 올바르지 않습니다. 다시 로그인해 주세요.")
