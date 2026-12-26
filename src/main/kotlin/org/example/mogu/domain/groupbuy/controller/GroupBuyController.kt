package org.example.mogu.domain.groupbuy.controller

import jakarta.validation.Valid
import org.example.mogu.domain.groupbuy.dto.request.ChangeSoldOutRequest
import org.example.mogu.domain.groupbuy.dto.request.ChangeStatusRequest
import org.example.mogu.domain.groupbuy.dto.request.CreateGroupBuyRequest
import org.example.mogu.domain.groupbuy.dto.request.PricePreviewRequest
import org.example.mogu.domain.groupbuy.dto.request.UpdateGroupBuyRequest
import org.example.mogu.domain.groupbuy.entity.Category
import org.example.mogu.domain.groupbuy.entity.GroupBuyStatus
import org.example.mogu.domain.groupbuy.service.GroupBuyService
import org.example.mogu.global.security.userId
import org.springframework.http.HttpStatus
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/group-buys")
class GroupBuyController(private val groupBuyService: GroupBuyService) {
    @GetMapping
    fun getList(
        @RequestParam category: Category?,
        @RequestParam status: GroupBuyStatus?,
        @RequestParam cursor: Long?,
    ) = groupBuyService.getList(category, status, cursor)

    @GetMapping("/{groupBuyId}")
    fun getDetail(auth: Authentication, @PathVariable groupBuyId: Long) =
        groupBuyService.getDetail(auth.userId(), groupBuyId)

    @PostMapping("/price-previews")
    fun previewPrice(auth: Authentication, @Valid @RequestBody request: PricePreviewRequest) =
        groupBuyService.previewPrice(auth.userId(), request)

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun create(auth: Authentication, @Valid @RequestBody request: CreateGroupBuyRequest) =
        groupBuyService.create(auth.userId(), request)

    @PatchMapping("/{groupBuyId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun update(
        auth: Authentication,
        @PathVariable groupBuyId: Long,
        @Valid @RequestBody request: UpdateGroupBuyRequest,
    ) {
        groupBuyService.update(auth.userId(), groupBuyId, request)
    }

    @PatchMapping("/{groupBuyId}/status")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun changeStatus(
        auth: Authentication,
        @PathVariable groupBuyId: Long,
        @RequestBody request: ChangeStatusRequest,
    ) {
        groupBuyService.changeStatus(auth.userId(), groupBuyId, request)
    }

    @PatchMapping("/{groupBuyId}/options/{optionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun changeSoldOut(
        auth: Authentication,
        @PathVariable groupBuyId: Long,
        @PathVariable optionId: Long,
        @RequestBody request: ChangeSoldOutRequest,
    ) {
        groupBuyService.changeSoldOut(auth.userId(), groupBuyId, optionId, request)
    }
}
