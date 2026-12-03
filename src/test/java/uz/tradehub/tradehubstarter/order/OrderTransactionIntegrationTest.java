package uz.tradehub.tradehubstarter.order;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.jdbc.core.JdbcTemplate;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import uz.tradehub.tradehubstarter.order.dto.OrderCreateRequest;
import uz.tradehub.tradehubstarter.order.mapper.OrderMapper;
import uz.tradehub.tradehubstarter.product.Product;
import uz.tradehub.tradehubstarter.product.ProductRepository;
import uz.tradehub.tradehubstarter.user.Role;
import uz.tradehub.tradehubstarter.user.User;
import uz.tradehub.tradehubstarter.user.UserRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringBootTest
@ActiveProfiles("test")
class OrderTransactionIntegrationTest {

    @Autowired
    private OrderService orderService;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockitoSpyBean
    private OrderMapper orderMapper;

    @Test
    void create_shouldRollbackOrderAndStockOnException() {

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
                            "Rollback test product",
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

            var authentication =
                    new UsernamePasswordAuthenticationToken(
                            user.getUsername(),
                            null,
                            List.of(
                                    new SimpleGrantedAuthority(
                                            "ROLE_CUSTOMER"
                                    )
                            )
                    );

            SecurityContextHolder.getContext()
                    .setAuthentication(authentication);

            var failure = new IllegalStateException(
                    "Simulated mapper failure"
            );

            doAnswer(invocation -> {

                entityManager.flush();

                assertEquals(7, readStock(productId));
                assertEquals(1L, countOrders(productId));

                throw failure;

            }).when(orderMapper)
                    .toResponse(any(Order.class));

            // Act
            var exception = assertThrows(
                    IllegalStateException.class,
                    () -> orderService.create(
                            new OrderCreateRequest(productId, 3)
                    )
            );

            // Assert
            assertSame(failure, exception);

            assertEquals(10, readStock(productId));
            assertEquals(0L, countOrders(productId));

        } finally {

            SecurityContextHolder.clearContext();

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

    private Integer readStock(Long productId) {
        return jdbcTemplate.queryForObject(
                "SELECT stock FROM products WHERE id = ?",
                Integer.class,
                productId
        );
    }

    private Long countOrders(Long productId) {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM orders WHERE product_id = ?",
                Long.class,
                productId
        );
    }
}
