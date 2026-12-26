package org.example.mogu.domain.groupbuy.dto.response

import org.example.mogu.domain.groupbuy.entity.GroupBuyNotice
import java.time.LocalDateTime

data class NoticeResponse(
    val id: Long,
    val title: String,
    val content: String,
    val createdAt: LocalDateTime,
) {
    companion object {
        fun from(notice: GroupBuyNotice) = NoticeResponse(notice.id, notice.title, notice.content, notice.createdAt)
    }
}
