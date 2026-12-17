package org.example.mogu.domain.groupbuy.service

import org.example.mogu.domain.groupbuy.entity.Favorite
import org.example.mogu.domain.groupbuy.repository.FavoriteRepository
import org.example.mogu.domain.groupbuy.repository.GroupBuyRepository
import org.example.mogu.domain.groupbuy.repository.getGroupBuy
import org.example.mogu.domain.user.exception.UserNotFoundException
import org.example.mogu.domain.user.repository.UserRepository
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class FavoriteService(
    private val favoriteRepository: FavoriteRepository,
    private val groupBuyRepository: GroupBuyRepository,
    private val userRepository: UserRepository,
) {
    @Transactional
    fun add(userId: Long, groupBuyId: Long) {
        if (favoriteRepository.existsByUserIdAndGroupBuyId(userId, groupBuyId)) return
        val user = userRepository.findByIdOrNull(userId) ?: throw UserNotFoundException()
        favoriteRepository.save(Favorite(user, groupBuyRepository.getGroupBuy(groupBuyId)))
    }

    @Transactional
    fun remove(userId: Long, groupBuyId: Long) {
        favoriteRepository.deleteByUserIdAndGroupBuyId(userId, groupBuyId)
    }
}