package org.example.mogu.global.config

import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.jdbc.core.JdbcTemplate
import kotlin.test.assertEquals

@SpringBootTest
class DatabaseSessionConfigTest @Autowired constructor(
    private val jdbcTemplate: JdbcTemplate,
) {
    @Test
    fun `DB 세션의 락 대기 시간은 5초다`() {
        assertEquals(5, jdbcTemplate.queryForObject("select @@session.innodb_lock_wait_timeout", Int::class.java))
    }
}
