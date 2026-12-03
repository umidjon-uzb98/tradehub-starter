package uz.tradehub.tradehubstarter;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.dao.DataIntegrityViolationException;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:postgresql://localhost:5432/tradehub_fresh_v38_test"
})
@ActiveProfiles("test")
class LiquibaseFreshIntegrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void freshInstall_shouldApplyAllRequiredMigrations() {

        assertEquals(
                "tradehub_fresh_v38_test",
                jdbcTemplate.queryForObject(
                        "SELECT current_database()",
                        String.class
                )
        );

        Long migrationCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM databasechangelog",
                Long.class
        );

        assertEquals(37L, migrationCount);

        Long orderVersionMigration = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM databasechangelog
                WHERE id = '038-add-order-version'
                  AND exectype = 'EXECUTED'
                """,
                Long.class
        );

        assertEquals(1L, orderVersionMigration);

        Boolean locked = jdbcTemplate.queryForObject(
                "SELECT locked FROM databasechangeloglock WHERE id = 1",
                Boolean.class
        );

        assertEquals(Boolean.FALSE, locked);
    }

    @Test
    void freshInstall_shouldCreateOrderVersionColumn() {

        String nullable = jdbcTemplate.queryForObject(
                """
                SELECT is_nullable
                FROM information_schema.columns
                WHERE table_schema = 'public'
                  AND table_name = 'orders'
                  AND column_name = 'version'
                """,
                String.class
        );

        assertEquals("NO", nullable);

        String dataType = jdbcTemplate.queryForObject(
                """
                SELECT data_type
                FROM information_schema.columns
                WHERE table_schema = 'public'
                  AND table_name = 'orders'
                  AND column_name = 'version'
                """,
                String.class
        );

        assertEquals("bigint", dataType);
    }

    @Test
    void foreignKey_shouldRejectNonexistentProduct() {

        assertEquals(
                "tradehub_fresh_v38_test",
                jdbcTemplate.queryForObject(
                        "SELECT current_database()",
                        String.class
                )
        );

        assertEquals(
                0L,
                jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM products WHERE id = -1",
                        Long.class
                )
        );

        DataIntegrityViolationException exception =
                assertThrows(
                        DataIntegrityViolationException.class,
                        () -> jdbcTemplate.update(
                                """
                                INSERT INTO orders
                                    (product_id, quantity,
                                     total_price, status)
                                VALUES
                                    (-1, 1, 500.00, 'PENDING')
                                """
                        )
                );

        assertTrue(
                exception.getMostSpecificCause()
                        .getMessage()
                        .contains("fk_orders_product")
        );
    }
}