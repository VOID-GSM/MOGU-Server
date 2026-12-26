package org.example.mogu.domain.groupbuy.service

import org.example.mogu.domain.groupbuy.entity.Category
import org.example.mogu.domain.groupbuy.entity.GroupBuy
import org.example.mogu.domain.groupbuy.repository.FavoriteRepository
import org.example.mogu.domain.groupbuy.repository.GroupBuyRepository
import org.example.mogu.domain.user.entity.User
import org.example.mogu.domain.user.repository.UserRepository
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime
import kotlin.test.assertEquals

@SpringBootTest
@Transactional
class FavoriteServiceTest @Autowired constructor(
    private val favoriteService: FavoriteService,
    private val favoriteRepository: FavoriteRepository,
    private val userRepository: UserRepository,
    private val groupBuyRepository: GroupBuyRepository,
) {
    @Test
    fun `같은 공구를 두 번 찜해도 하나만 저장된다`() {
        val (user, groupBuy) = saveUserAndGroupBuy()

        favoriteService.add(user.id, groupBuy.id)
        favoriteService.add(user.id, groupBuy.id)

        assertEquals(1, favoriteRepository.findAllByUserIdOrderByIdDesc(user.id).size)
    }

    @Test
    fun `찜하지 않은 공구를 해제해도 예외가 나지 않는다`() {
        val (user, groupBuy) = saveUserAndGroupBuy()

        favoriteService.add(user.id, groupBuy.id)
        favoriteService.remove(user.id, groupBuy.id)
        favoriteService.remove(user.id, groupBuy.id)

        assertEquals(0, favoriteRepository.findAllByUserIdOrderByIdDesc(user.id).size)
    }

    private fun saveUserAndGroupBuy(): Pair<User, GroupBuy> {
        val user = userRepository.save(User(email = "a@test.gsm.hs.kr", name = "a"))
        val groupBuy = groupBuyRepository.save(
            GroupBuy(user, "공구", Category.FOOD, "설명", 3000, LocalDateTime.now().plusDays(1)),
        )
        return user to groupBuy
    }
}
