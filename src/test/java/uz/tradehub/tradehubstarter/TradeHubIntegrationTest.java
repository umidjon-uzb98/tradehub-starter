package uz.tradehub.tradehubstarter;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class TradeHubIntegrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void contextLoads() {
        // Spring ApplicationContext yuklanishini tekshirish
    }

    @Test
    void shouldConnectToTestDatabase() {

        String database = jdbcTemplate.queryForObject(
                "SELECT current_database()",
                String.class
        );

        assertEquals("tradehub_integration_test", database);
    }

    @Test
    void liquibaseShouldCreateRequiredTables() {

        Long tableCount = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM information_schema.tables
                WHERE table_schema = 'public'
                  AND table_name IN (
                      'products',
                      'orders',
                      'users',
                      'databasechangelog'
                  )
                """,
                Long.class
        );

        assertEquals(4L, tableCount);
    }
}