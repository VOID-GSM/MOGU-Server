package org.example.mogu.domain.groupbuy.service

import org.example.mogu.domain.groupbuy.dto.request.CreateNoticeRequest
import org.example.mogu.domain.groupbuy.dto.request.UpdateNoticeRequest
import org.example.mogu.domain.groupbuy.dto.response.NoticeResponse
import org.example.mogu.domain.groupbuy.entity.GroupBuyNotice
import org.example.mogu.domain.groupbuy.exception.GroupBuyNotFoundException
import org.example.mogu.domain.groupbuy.exception.GroupBuyNoticeNotFoundException
import org.example.mogu.domain.groupbuy.repository.GroupBuyNoticeRepository
import org.example.mogu.domain.groupbuy.repository.GroupBuyRepository
import org.example.mogu.domain.groupbuy.repository.getOwnedGroupBuy
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
@Transactional(readOnly = true)
class GroupBuyNoticeService(
    private val groupBuyRepository: GroupBuyRepository,
    private val noticeRepository: GroupBuyNoticeRepository,
) {
    fun getNotices(groupBuyId: Long): List<NoticeResponse> {
        if (!groupBuyRepository.existsById(groupBuyId)) throw GroupBuyNotFoundException()
        return noticeRepository.findAllByGroupBuyIdOrderByIdDesc(groupBuyId).map(NoticeResponse::from)
    }

    @Transactional
    fun create(userId: Long, groupBuyId: Long, request: CreateNoticeRequest): NoticeResponse {
        val groupBuy = groupBuyRepository.getOwnedGroupBuy(groupBuyId, userId)
        return NoticeResponse.from(noticeRepository.save(GroupBuyNotice(groupBuy, request.title, request.content)))
    }

    @Transactional
    fun update(userId: Long, groupBuyId: Long, noticeId: Long, request: UpdateNoticeRequest) {
        groupBuyRepository.getOwnedGroupBuy(groupBuyId, userId)
        findNotice(groupBuyId, noticeId).update(request.title, request.content)
    }

    @Transactional
    fun delete(userId: Long, groupBuyId: Long, noticeId: Long) {
        groupBuyRepository.getOwnedGroupBuy(groupBuyId, userId)
        noticeRepository.delete(findNotice(groupBuyId, noticeId))
    }

    private fun findNotice(groupBuyId: Long, noticeId: Long): GroupBuyNotice =
        noticeRepository.findByIdAndGroupBuyId(noticeId, groupBuyId) ?: throw GroupBuyNoticeNotFoundException()
}
