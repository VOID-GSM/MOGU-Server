package org.example.mogu.domain.notification.repository

import org.example.mogu.domain.notification.dto.response.NotificationResponse
import org.example.mogu.domain.notification.entity.NotificationType
import org.springframework.dao.DuplicateKeyException
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Repository
import java.sql.Types
import java.time.LocalDateTime

@Repository
class NotificationRepository(private val jdbc: JdbcClient) {
    fun findPage(userId: Long, cursor: Long?, limit: Int): List<NotificationResponse> =
        jdbc.sql(
            """
            select id, group_buy_id, type, message, created_at, read_at
            from notification
            where user_id = :userId and (:cursor is null or id < :cursor)
            order by id desc limit :limit
            """,
        ).param("userId", userId).param("cursor", cursor, Types.BIGINT).param("limit", limit)
            .query { rs, _ ->
                NotificationResponse(
                    rs.getLong("id"), rs.getObject("group_buy_id", Long::class.javaObjectType),
                    NotificationType.valueOf(rs.getString("type")), rs.getString("message"),
                    rs.getObject("created_at", LocalDateTime::class.java),
                    rs.getObject("read_at", LocalDateTime::class.java),
                )
            }.list()

    fun exists(userId: Long, id: Long): Boolean =
        jdbc.sql("select id from notification where user_id = :userId and id = :id")
            .param("userId", userId).param("id", id).query(Long::class.java).optional().isPresent

    fun markRead(userId: Long, id: Long, now: LocalDateTime): Int =
        jdbc.sql("update notification set read_at = :now where user_id = :userId and id = :id and read_at is null")
            .param("now", now).param("userId", userId).param("id", id).update()

    fun markAllRead(userId: Long, now: LocalDateTime) {
        jdbc.sql("update notification set read_at = :now where user_id = :userId and read_at is null")
            .param("now", now).param("userId", userId).update()
    }

    fun claimEvent(groupBuyId: Long, type: NotificationType, occurrence: String): Boolean =
        try {
            jdbc.sql("insert into notification_event (group_buy_id, type, occurrence) values (:groupBuyId, :type, :occurrence)")
                .param("groupBuyId", groupBuyId).param("type", type.name).param("occurrence", occurrence).update()
            true
        } catch (_: DuplicateKeyException) {
            false
        }

    fun insertForRecipients(
        groupBuyId: Long,
        type: NotificationType,
        eventKey: String,
        recipientIds: Collection<Long>,
        message: String,
        now: LocalDateTime,
    ) {
        recipientIds.distinct().sorted().chunked(500).forEach { ids ->
            jdbc.sql(
                """
                insert into notification (user_id, group_buy_id, type, event_key, message, created_at)
                select u.id, :groupBuyId, :type, :eventKey, :message, :now
                from users u
                where u.id in (:ids)
                  and (:mandatory or not exists (
                      select 1 from notification_disabled_type d where d.user_id = u.id and d.type = :type
                  ))
                order by u.id
                """,
            ).param("groupBuyId", groupBuyId).param("type", type.name).param("eventKey", eventKey)
                .param("message", message).param("now", now).param("ids", ids)
                .param("mandatory", type.mandatory).update()
        }
    }

    fun insertOwnerPaymentReminders(now: LocalDateTime) {
        jdbc.sql(
            """
            insert into notification (user_id, group_buy_id, type, event_key, message, created_at)
            select g.owner_id, null, :type, :day, '아직 확인하지 않은 입금 신고가 있습니다.', :now
            from group_buy g
            where g.status <> 'CANCELED'
              and exists (
                  select 1 from participation p join payment pay on pay.participation_id = p.id
                  where p.group_buy_id = g.id and pay.status = 'REPORTED'
              )
              and not exists (
                  select 1 from notification_disabled_type d where d.user_id = g.owner_id and d.type = :type
              )
            group by g.owner_id
            order by g.owner_id
            on duplicate key update read_at = notification.read_at
            """,
        ).param("type", NotificationType.OWNER_PAYMENT_REVIEW_REMINDER.name)
            .param("now", now).param("day", now.toLocalDate().toString()).update()
    }
}
