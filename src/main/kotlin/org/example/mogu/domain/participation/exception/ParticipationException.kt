package org.example.mogu.domain.participation.exception

import org.example.mogu.global.exception.MoguException
import org.springframework.http.HttpStatus

class ParticipationNotFoundException : MoguException(HttpStatus.NOT_FOUND, "참여 내역을 찾을 수 없습니다.")
class AlreadyParticipatedException : MoguException(HttpStatus.CONFLICT, "이미 참여한 공구입니다.")
class PaymentNotFoundException : MoguException(HttpStatus.NOT_FOUND, "입금 내역을 찾을 수 없습니다.")
class InvalidPaymentStatusChangeException : MoguException(HttpStatus.CONFLICT, "현재 입금 상태에서는 바꿀 수 없습니다.")
class PickupSlotNotSelectableException :
    MoguException(HttpStatus.CONFLICT, "완료되거나 취소된 공구는 수령 시간대를 고를 수 없습니다.")
