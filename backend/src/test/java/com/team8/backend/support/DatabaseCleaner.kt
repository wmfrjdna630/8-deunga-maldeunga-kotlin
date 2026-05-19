package com.team8.backend.support

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional

@Component
class DatabaseCleaner(
    private val jdbcTemplate: JdbcTemplate,
) {
    private val tableNames: List<String> by lazy {
        jdbcTemplate
            .queryForList(
                """
                SELECT TABLE_NAME
                FROM INFORMATION_SCHEMA.TABLES
                WHERE TABLE_SCHEMA = 'PUBLIC'
                  AND TABLE_TYPE = 'BASE TABLE'
                """.trimIndent(),
                String::class.java,
            ).filterNotNull()
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    fun clean() {
        jdbcTemplate.execute("SET REFERENTIAL_INTEGRITY FALSE")
        try {
            tableNames.forEach { tableName ->
                jdbcTemplate.execute("DELETE FROM \"$tableName\"")
            }
        } finally {
            jdbcTemplate.execute("SET REFERENTIAL_INTEGRITY TRUE")
        }
    }
}
