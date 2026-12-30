package org.example.mogu.domain.groupbuy.exception

import org.example.mogu.global.exception.MoguException
import org.springframework.http.HttpStatus

class GroupBuyNotFoundException : MoguException(HttpStatus.NOT_FOUND, "공구를 찾을 수 없습니다.")
class GroupBuyOptionNotFoundException : MoguException(HttpStatus.NOT_FOUND, "옵션을 찾을 수 없습니다.")
class GroupBuyNoticeNotFoundException : MoguException(HttpStatus.NOT_FOUND, "공지를 찾을 수 없습니다.")
class NotGroupBuyOwnerException : MoguException(HttpStatus.FORBIDDEN, "공구 개설자만 할 수 있습니다.")
class NotGroupBuyParticipantException : MoguException(HttpStatus.FORBIDDEN, "공구 참여자만 볼 수 있습니다.")
class GroupBuyNotRecruitingException : MoguException(HttpStatus.CONFLICT, "모집 중인 공구만 수정할 수 있습니다.")
class GroupBuyNotJoinableException :
    MoguException(HttpStatus.CONFLICT, "모집 중이고 마감 전인 공구에만 참여하거나 참여 내용을 바꿀 수 있습니다.")
class PickupSlotNotFoundException : MoguException(HttpStatus.NOT_FOUND, "수령 시간대를 찾을 수 없습니다.")
class InvalidGroupBuyStatusChangeException : MoguException(HttpStatus.CONFLICT, "현재 상태에서 바꿀 수 없는 상태입니다.")
class SoldOutOptionException : MoguException(HttpStatus.CONFLICT, "품절된 옵션입니다.")
class GroupBuyNotSettleableException :
    MoguException(HttpStatus.CONFLICT, "최종 가격은 모집 마감 상태에서 한 번만 확정할 수 있습니다.")
class GroupBuyNotSettledException : MoguException(HttpStatus.CONFLICT, "최종 가격을 확정한 뒤에 완료할 수 있습니다.")
class GroupBuyNotCancelableException :
    MoguException(HttpStatus.CONFLICT, "확인하지 않은 송금 신고가 있어 공구를 취소할 수 없습니다.")
class GroupBuyCanceledException : MoguException(HttpStatus.CONFLICT, "취소된 공구입니다.")
class FinalShippingFeeExceededException :
    MoguException(HttpStatus.BAD_REQUEST, "최종 배송비는 예상 배송비보다 클 수 없습니다.")
class ShippingFeeIncreaseNotAllowedException :
    MoguException(HttpStatus.CONFLICT, "참여자가 있는 공구는 배송비를 올릴 수 없습니다.")
