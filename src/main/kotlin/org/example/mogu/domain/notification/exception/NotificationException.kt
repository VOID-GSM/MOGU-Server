package org.example.mogu.domain.notification.exception

import org.example.mogu.global.exception.MoguException
import org.springframework.http.HttpStatus

class NotificationNotFoundException : MoguException(HttpStatus.NOT_FOUND, "알림을 찾을 수 없습니다.")

class MandatoryNotificationException : MoguException(HttpStatus.BAD_REQUEST, "입금 요청 알림은 끌 수 없습니다.")
