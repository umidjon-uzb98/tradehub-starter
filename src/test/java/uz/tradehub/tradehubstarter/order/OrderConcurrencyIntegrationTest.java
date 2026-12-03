package uz.tradehub.tradehubstarter.order;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.jdbc.core.JdbcTemplate;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import uz.tradehub.tradehubstarter.exception.InsufficientStockException;
import uz.tradehub.tradehubstarter.order.dto.OrderCreateRequest;
import uz.tradehub.tradehubstarter.product.Product;
import uz.tradehub.tradehubstarter.product.ProductRepository;
import uz.tradehub.tradehubstarter.user.Role;
import uz.tradehub.tradehubstarter.user.User;
import uz.tradehub.tradehubstarter.user.UserRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class OrderConcurrencyIntegrationTest {

    @Autowired
    private OrderService orderService;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void create_shouldPreventOverselling() throws Exception {

        assertEquals(
                "tradehub_integration_test",
                jdbcTemplate.queryForObject(
                        "SELECT current_database()",
                        String.class
                )
        );

        String suffix = UUID.randomUUID().toString();
        String username = "customer-" + suffix;
        String sku = "SKU-" + suffix;

        ExecutorService executor =
                Executors.newFixedThreadPool(2);

        try {

            // Arrange
            User user = userRepository.save(
                    new User(
                            username,
                            "test-password-hash",
                            Role.CUSTOMER
                    )
            );

            Product product = productRepository.save(
                    new Product(
                            "Laptop-" + suffix,
                            new BigDecimal("500.00"),
                            10,
                            "Concurrency test product",
                            sku,
                            null,
                            null,
                            null,
                            null,
                            12,
                            null
                    )
            );

            Long productId = product.getId();

            CyclicBarrier barrier = new CyclicBarrier(2);

            // Act
            Future<Boolean> first = executor.submit(
                    () -> createOrder(
                            productId, user.getUsername(), barrier
                    )
            );

            Future<Boolean> second = executor.submit(
                    () -> createOrder(
                            productId, user.getUsername(), barrier
                    )
            );

            boolean firstResult =
                    first.get(30, TimeUnit.SECONDS);

            boolean secondResult =
                    second.get(30, TimeUnit.SECONDS);

            // Assert
            assertNotEquals(firstResult, secondResult);

            Integer stock = jdbcTemplate.queryForObject(
                    "SELECT stock FROM products WHERE id = ?",
                    Integer.class,
                    productId
            );

            Long orderCount = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM orders WHERE product_id = ?",
                    Long.class,
                    productId
            );

            assertEquals(2, stock);
            assertEquals(1L, orderCount);

        } finally {

            executor.shutdownNow();

            assertTrue(
                    executor.awaitTermination(10, TimeUnit.SECONDS),
                    "Worker threads did not terminate"
            );

            jdbcTemplate.update(
                    """
                    DELETE FROM orders
                    WHERE product_id IN (
                        SELECT id FROM products WHERE sku = ?
                    )
                    """,
                    sku
            );

            jdbcTemplate.update(
                    "DELETE FROM products WHERE sku = ?",
                    sku
            );

            jdbcTemplate.update(
                    "DELETE FROM users WHERE username = ?",
                    username
            );
        }
    }

    private boolean createOrder(
            Long productId,
            String username,
            CyclicBarrier barrier
    ) throws Exception {

        var authentication =
                new UsernamePasswordAuthenticationToken(
                        username,
                        null,
                        List.of(
                                new SimpleGrantedAuthority(
                                        "ROLE_CUSTOMER"
                                )
                        )
                );

        SecurityContextHolder.getContext()
                .setAuthentication(authentication);

        try {

            barrier.await(10, TimeUnit.SECONDS);

            orderService.create(
                    new OrderCreateRequest(productId, 8)
            );

            return true;

        } catch (InsufficientStockException ex) {

            return false;

        } finally {

            SecurityContextHolder.clearContext();
        }
    }
}