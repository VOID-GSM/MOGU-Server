package org.example.mogu.domain.notification.repository

import org.example.mogu.domain.groupbuy.entity.Category
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Repository
import java.time.LocalDateTime
import kotlin.jvm.optionals.getOrNull

@Repository
class CategoryNotificationQueue(private val jdbc: JdbcClient) {
    fun enqueue(groupBuyId: Long, category: Category, now: LocalDateTime) {
        jdbc.sql("insert into notification_category_queue (group_buy_id, category, queued_at) values (:id, :category, :now)")
            .param("id", groupBuyId).param("category", category.name).param("now", now).update()
    }

    fun findPending(now: LocalDateTime, afterId: Long, limit: Int): List<Long> =
        jdbc.sql(
            """
            select group_buy_id from notification_category_queue
            where queued_at <= :now and group_buy_id > :afterId
            order by group_buy_id limit :limit
            """,
        ).param("now", now).param("afterId", afterId).param("limit", limit).query { rs, _ -> rs.getLong(1) }.list()

    fun lockCategory(groupBuyId: Long): Category? =
        jdbc.sql("select category from notification_category_queue where group_buy_id = :id for update")
            .param("id", groupBuyId).query(String::class.java).optional().getOrNull()?.let(Category::valueOf)

    fun remove(groupBuyId: Long) {
        jdbc.sql("delete from notification_category_queue where group_buy_id = :id")
            .param("id", groupBuyId).update()
    }
}
