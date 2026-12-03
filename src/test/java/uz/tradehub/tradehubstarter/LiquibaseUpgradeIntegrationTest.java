package uz.tradehub.tradehubstarter;

import liquibase.Contexts;
import liquibase.LabelExpression;
import liquibase.Liquibase;
import liquibase.database.Database;
import liquibase.database.DatabaseFactory;
import liquibase.database.jvm.JdbcConnection;
import liquibase.resource.ClassLoaderResourceAccessor;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class LiquibaseUpgradeIntegrationTest {

    private static final String URL =
            "jdbc:postgresql://localhost:5432/tradehub_upgrade_test";

    private static final String CHANGELOG =
            "db/changelog/db.changelog-master.yaml";

    @Test
    void upgrade_shouldPreserveExistingData() throws Exception {

        String password = System.getenv("DB_PASSWORD");
        assertNotNull(password);

        String schema = "upgrade_" +
                UUID.randomUUID().toString().replace("-", "");

        JdbcTemplate adminJdbc = new JdbcTemplate(
                new DriverManagerDataSource(
                        URL, "postgres", password
                )
        );

        assertEquals(
                "tradehub_upgrade_test",
                adminJdbc.queryForObject(
                        "SELECT current_database()", String.class
                )
        );

        adminJdbc.execute("CREATE SCHEMA " + schema);

        try {
            DriverManagerDataSource dataSource =
                    new DriverManagerDataSource(
                            URL + "?currentSchema=" + schema,
                            "postgres",
                            password
                    );

            JdbcTemplate jdbc = new JdbcTemplate(dataSource);

            // 1. Install old database version
            migrate(dataSource, schema, 33);

            assertEquals(
                    33L,
                    jdbc.queryForObject(
                            "SELECT COUNT(*) FROM databasechangelog",
                            Long.class
                    )
            );

            assertEquals(
                    0L,
                    jdbc.queryForObject(
                            """
                            SELECT COUNT(*)
                            FROM information_schema.columns
                            WHERE table_schema = ?
                              AND table_name = 'orders'
                              AND column_name = 'version'
                            """,
                            Long.class,
                            schema
                    )
            );

            // 2. Insert legacy data
            Long productId = jdbc.queryForObject(
                    """
                    INSERT INTO products
                        (name, price, stock, sku, warranty_months)
                    VALUES
                        ('Legacy Laptop', 500.00, 7, 'LEGACY-001', 12)
                    RETURNING id
                    """,
                    Long.class
            );

            Long orderId = jdbc.queryForObject(
                    """
                    INSERT INTO orders
                        (product_id, quantity, total_price, status)
                    VALUES
                        (?, 3, 1500.00, 'PENDING')
                    RETURNING id
                    """,
                    Long.class,
                    productId
            );

            // 3. Upgrade to latest database version
            migrate(dataSource, schema, null);

            // 4. Verify migrations
            assertEquals(
                    37L,
                    jdbc.queryForObject(
                            "SELECT COUNT(*) FROM databasechangelog",
                            Long.class
                    )
            );

            // 5. Verify legacy product
            assertEquals(
                    7,
                    jdbc.queryForObject(
                            "SELECT stock FROM products WHERE id = ?",
                            Integer.class,
                            productId
                    )
            );

            assertEquals(
                    0L,
                    jdbc.queryForObject(
                            "SELECT version FROM products WHERE id = ?",
                            Long.class,
                            productId
                    )
            );

            // 6. Verify legacy order
            assertEquals(
                    3,
                    jdbc.queryForObject(
                            "SELECT quantity FROM orders WHERE id = ?",
                            Integer.class,
                            orderId
                    )
            );

            assertEquals(
                    new BigDecimal("1500.00"),
                    jdbc.queryForObject(
                            "SELECT total_price FROM orders WHERE id = ?",
                            BigDecimal.class,
                            orderId
                    )
            );

            assertEquals(
                    "PENDING",
                    jdbc.queryForObject(
                            "SELECT status FROM orders WHERE id = ?",
                            String.class,
                            orderId
                    )
            );

            assertEquals(
                    0L,
                    jdbc.queryForObject(
                            "SELECT version FROM orders WHERE id = ?",
                            Long.class,
                            orderId
                    )
            );

            assertNull(
                    jdbc.queryForObject(
                            "SELECT user_id FROM orders WHERE id = ?",
                            Long.class,
                            orderId
                    )
            );

        } finally {
            // Remove only the schema created by this test
            adminJdbc.execute(
                    "DROP SCHEMA " + schema + " CASCADE"
            );
        }
    }

    private void migrate(
            DriverManagerDataSource dataSource,
            String schema,
            Integer count
    ) throws Exception {

        try (var connection = dataSource.getConnection()) {

            Database database = DatabaseFactory.getInstance()
                    .findCorrectDatabaseImplementation(
                            new JdbcConnection(connection)
                    );

            database.setDefaultSchemaName(schema);
            database.setLiquibaseSchemaName(schema);

            try (Liquibase liquibase = new Liquibase(
                    CHANGELOG,
                    new ClassLoaderResourceAccessor(),
                    database
            )) {

                Contexts contexts = new Contexts("test");
                LabelExpression labels = new LabelExpression();

                if (count == null) {
                    liquibase.update(contexts, labels);
                } else {
                    liquibase.update(count, contexts, labels);
                }
            }
        }
    }
}