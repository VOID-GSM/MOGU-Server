package org.example.mogu.domain.groupbuy.controller

import jakarta.validation.Valid
import org.example.mogu.domain.groupbuy.dto.request.CreateNoticeRequest
import org.example.mogu.domain.groupbuy.dto.request.UpdateNoticeRequest
import org.example.mogu.domain.groupbuy.service.GroupBuyNoticeService
import org.example.mogu.global.security.userId
import org.springframework.http.HttpStatus
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/group-buys/{groupBuyId}/notices")
class GroupBuyNoticeController(private val noticeService: GroupBuyNoticeService) {
    @GetMapping
    fun getNotices(@PathVariable groupBuyId: Long) = noticeService.getNotices(groupBuyId)

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun create(
        auth: Authentication,
        @PathVariable groupBuyId: Long,
        @Valid @RequestBody request: CreateNoticeRequest,
    ) = noticeService.create(auth.userId(), groupBuyId, request)

    @PatchMapping("/{noticeId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun update(
        auth: Authentication,
        @PathVariable groupBuyId: Long,
        @PathVariable noticeId: Long,
        @Valid @RequestBody request: UpdateNoticeRequest,
    ) {
        noticeService.update(auth.userId(), groupBuyId, noticeId, request)
    }

    @DeleteMapping("/{noticeId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun delete(auth: Authentication, @PathVariable groupBuyId: Long, @PathVariable noticeId: Long) {
        noticeService.delete(auth.userId(), groupBuyId, noticeId)
    }
}
