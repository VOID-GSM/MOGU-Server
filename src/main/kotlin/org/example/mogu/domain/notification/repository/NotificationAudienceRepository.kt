package org.example.mogu.domain.notification.repository

import org.example.mogu.domain.groupbuy.entity.Category
import org.example.mogu.domain.notification.entity.NotificationType
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Repository
import java.time.LocalDateTime

@Repository
class NotificationAudienceRepository(private val jdbc: JdbcClient) {
    fun participants(groupBuyId: Long): List<Long> =
        jdbc.sql("select user_id from participation where group_buy_id = :id")
            .param("id", groupBuyId).query { rs, _ -> rs.getLong(1) }.list()

    fun favoritesWithoutParticipation(groupBuyId: Long): List<Long> =
        jdbc.sql(
            """
            select f.user_id from favorite f
            where f.group_buy_id = :id and not exists (
                select 1 from participation p where p.group_buy_id = f.group_buy_id and p.user_id = f.user_id
            )
            """,
        ).param("id", groupBuyId).query { rs, _ -> rs.getLong(1) }.list()

    fun subscribers(category: Category): List<Long> =
        jdbc.sql("select user_id from user_subscribed_category where category = :category")
            .param("category", category.name).query { rs, _ -> rs.getLong(1) }.list()

    fun deadlineCandidates(now: LocalDateTime, until: LocalDateTime, type: NotificationType, afterId: Long, limit: Int): List<Long> =
        jdbc.sql(
            """
            select g.id from group_buy g
            where g.status = 'RECRUITING' and g.deadline > :now and g.deadline <= :until and g.id > :afterId
              and not exists (
                  select 1 from notification_event e where e.group_buy_id = g.id and e.type = :type
                    and e.occurrence = date_format(g.deadline, '%Y-%m-%dT%H:%i:%s.%f')
              )
            order by g.id limit :limit
            """,
        ).param("now", now).param("until", until).param("type", type.name)
            .param("afterId", afterId).param("limit", limit).query { rs, _ -> rs.getLong(1) }.list()
}
