package uz.tradehub.tradehubstarter.order;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.AfterEach;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import uz.tradehub.tradehubstarter.order.dto.OrderCreateRequest;
import uz.tradehub.tradehubstarter.product.Product;
import uz.tradehub.tradehubstarter.product.ProductRepository;
import uz.tradehub.tradehubstarter.user.Role;
import uz.tradehub.tradehubstarter.user.User;
import uz.tradehub.tradehubstarter.user.UserRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class OrderServiceIntegrationTest {

    @Autowired
    private OrderService orderService;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void create_shouldPersistOrderAndDecreaseStock() {

        // Test database xavfsizlik tekshiruvi
        assertEquals(
                "tradehub_integration_test",
                jdbcTemplate.queryForObject(
                        "SELECT current_database()",
                        String.class
                )
        );

        // Arrange
        String suffix = UUID.randomUUID().toString();

        User user = userRepository.save(
                new User(
                        "customer-" + suffix,
                        "test-password-hash",
                        Role.CUSTOMER
                )
        );

        Product product = productRepository.save(
                new Product(
                        "Laptop-" + suffix,
                        new BigDecimal("500.00"),
                        10,
                        "Integration test product",
                        "SKU-" + suffix,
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

        OrderCreateRequest request =
                new OrderCreateRequest(productId, 3);

        // Act
        orderService.create(request);

        entityManager.flush();
        entityManager.clear();

        // Assert
        Product updatedProduct = productRepository
                .findById(productId)
                .orElseThrow();

        var orders = orderRepository.findByUser_Username(
                user.getUsername(),
                PageRequest.of(0, 10)
        );

        assertEquals(1L, orders.getTotalElements());

        Order savedOrder = orders.getContent().getFirst();

        assertEquals(7, updatedProduct.getStock());

        assertEquals(3, savedOrder.getQuantity());

        assertEquals(
                new BigDecimal("1500.00"),
                savedOrder.getTotalPrice()
        );

        assertEquals(
                OrderStatus.PENDING,
                savedOrder.getStatus()
        );

        assertEquals(
                user.getId(),
                savedOrder.getUser().getId()
        );

        assertEquals(
                productId,
                savedOrder.getProduct().getId()
        );
    }
}