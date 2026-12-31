package org.example.mogu.domain.groupbuy.controller

import org.example.mogu.domain.groupbuy.entity.Category
import org.example.mogu.domain.groupbuy.entity.GroupBuy
import org.example.mogu.domain.groupbuy.repository.GroupBuyRepository
import org.example.mogu.domain.user.entity.User
import org.example.mogu.domain.user.repository.UserRepository
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.http.MediaType
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.patch
import org.springframework.test.web.servlet.post
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class GroupBuyControllerTest @Autowired constructor(
    private val mockMvc: MockMvc,
    private val userRepository: UserRepository,
    private val groupBuyRepository: GroupBuyRepository,
) {
    @Test
    fun `공구를 만들면 201이고 상세에서 옵션과 예상 배송비가 보인다`() {
        val owner = saveUser("owner")

        mockMvc.post("/group-buys") {
            with(user(owner.id.toString()))
            with(csrf())
            contentType = MediaType.APPLICATION_JSON
            content = createBody(options = """[{"name": "과자", "price": 1000}, {"name": "음료", "price": 1500}]""")
        }.andExpect { status { isCreated() } }

        val id = groupBuyRepository.findAllByOwnerIdOrderByIdDesc(owner.id).single().id
        mockMvc.get("/group-buys/$id") { with(user(owner.id.toString())) }
            .andExpect {
                status { isOk() }
                jsonPath("$.options.length()") { value(2) }
                jsonPath("$.expectedShippingShare") { value(3000) }
                jsonPath("$.maxShippingShare") { value(3000) }
                jsonPath("$.favorited") { value(false) }
            }
    }

    @Test
    fun `옵션 없이 만들면 400 ProblemDetail`() {
        val owner = saveUser("owner")

        mockMvc.post("/group-buys") {
            with(user(owner.id.toString()))
            with(csrf())
            contentType = MediaType.APPLICATION_JSON
            content = createBody(options = "[]")
        }.andExpect {
            status { isBadRequest() }
            content { contentType(MediaType.APPLICATION_PROBLEM_JSON) }
        }
    }

    @Test
    fun `옵션 가격이 1000만 원을 넘으면 400 ProblemDetail`() {
        val owner = saveUser("owner")

        mockMvc.post("/group-buys") {
            with(user(owner.id.toString()))
            with(csrf())
            contentType = MediaType.APPLICATION_JSON
            content = createBody(options = """[{"name": "노트북", "price": 10000001}]""")
        }.andExpect {
            status { isBadRequest() }
            content { contentType(MediaType.APPLICATION_PROBLEM_JSON) }
        }
    }

    @Test
    fun `배송비가 100만 원을 넘으면 400 ProblemDetail`() {
        val owner = saveUser("owner")

        mockMvc.post("/group-buys") {
            with(user(owner.id.toString()))
            with(csrf())
            contentType = MediaType.APPLICATION_JSON
            content = createBody(options = """[{"name": "과자", "price": 1000}]""", shippingFee = 1_000_001)
        }.andExpect {
            status { isBadRequest() }
            content { contentType(MediaType.APPLICATION_PROBLEM_JSON) }
        }
    }

    @Test
    fun `배송비를 100만 원 넘게 수정하면 400 ProblemDetail`() {
        val owner = saveUser("owner")
        val groupBuy = saveGroupBuy(owner)

        mockMvc.patch("/group-buys/${groupBuy.id}") {
            with(user(owner.id.toString()))
            with(csrf())
            contentType = MediaType.APPLICATION_JSON
            content = """{"shippingFee": 1000001}"""
        }.andExpect {
            status { isBadRequest() }
            content { contentType(MediaType.APPLICATION_PROBLEM_JSON) }
        }
    }

    @Test
    fun `최종 배송비를 100만 원 넘게 확정하면 400 ProblemDetail`() {
        val owner = saveUser("owner")
        val groupBuy = saveGroupBuy(owner)

        mockMvc.post("/group-buys/${groupBuy.id}/settlements") {
            with(user(owner.id.toString()))
            with(csrf())
            contentType = MediaType.APPLICATION_JSON
            content = """{"finalShippingFee": 1000001}"""
        }.andExpect {
            status { isBadRequest() }
            content { contentType(MediaType.APPLICATION_PROBLEM_JSON) }
        }
    }

    @Test
    fun `개설자가 아니면 수정할 때 403 ProblemDetail`() {
        val groupBuy = saveGroupBuy(saveUser("owner"))
        val other = saveUser("other")

        mockMvc.patch("/group-buys/${groupBuy.id}") {
            with(user(other.id.toString()))
            with(csrf())
            contentType = MediaType.APPLICATION_JSON
            content = """{"title": "바꾼 제목"}"""
        }.andExpect {
            status { isForbidden() }
            content { contentType(MediaType.APPLICATION_PROBLEM_JSON) }
        }
    }

    @Test
    fun `목록은 카테고리로 거르고 커서보다 작은 id부터 최신순으로 준다`() {
        val owner = saveUser("owner")
        val olderFood = saveGroupBuy(owner, Category.FOOD)
        saveGroupBuy(owner, Category.DAILY)
        val newerFood = saveGroupBuy(owner, Category.FOOD)

        mockMvc.get("/group-buys") {
            with(user(owner.id.toString()))
            param("category", "FOOD")
            param("cursor", newerFood.id.toString())
        }.andExpect {
            status { isOk() }
            jsonPath("$.items[0].id") { value(olderFood.id) }
        }
    }

    private fun createBody(options: String, shippingFee: Int = 3000) = """
        {
          "title": "과자 공구",
          "category": "FOOD",
          "description": "과자 같이 사요",
          "shippingFee": $shippingFee,
          "deadline": "${LocalDateTime.now().plusDays(3).withNano(0)}",
          "options": $options
        }
    """.trimIndent()

    private fun saveUser(key: String): User =
        userRepository.save(User(email = "$key@test.gsm.hs.kr", name = key))

    private fun saveGroupBuy(owner: User, category: Category = Category.FOOD): GroupBuy =
        groupBuyRepository.save(GroupBuy(owner, "공구", category, "설명", 3000, LocalDateTime.now().plusDays(1)))
}
