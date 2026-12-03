package uz.tradehub.tradehubstarter.order;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import uz.tradehub.tradehubstarter.product.Product;
import uz.tradehub.tradehubstarter.product.ProductRepository;
import uz.tradehub.tradehubstarter.user.Role;
import uz.tradehub.tradehubstarter.user.User;
import uz.tradehub.tradehubstarter.user.UserRepository;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class OrderRepositoryIntegrationTest {

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void findByUser_Username_shouldReturnOnlyOwnOrders() {

        // Arrange
        String suffix = UUID.randomUUID().toString();

        User customerA = userRepository.save(
                new User(
                        "customer-a-" + suffix,
                        "test-password-hash",
                        Role.CUSTOMER
                )
        );

        User customerB = userRepository.save(
                new User(
                        "customer-b-" + suffix,
                        "test-password-hash",
                        Role.CUSTOMER
                )
        );

        Product product = productRepository.save(
                new Product(
                        "Laptop-" + suffix,
                        new BigDecimal("500.00"),
                        10,
                        "Test product",
                        "SKU-" + suffix,
                        null,
                        null,
                        null,
                        null,
                        12,
                        null
                )
        );

        Order orderA = orderRepository.save(
                new Order(product, 3, customerA)
        );

        Order orderB = orderRepository.save(
                new Order(product, 2, customerB)
        );

        entityManager.flush();
        entityManager.clear();

        // Act
        Page<Order> result =
                orderRepository.findByUser_Username(
                        customerA.getUsername(),
                        PageRequest.of(0, 10)
                );

        // Assert
        assertEquals(1L, result.getTotalElements());

        assertEquals(
                orderA.getId(),
                result.getContent().getFirst().getId()
        );

        assertNotEquals(
                orderB.getId(),
                result.getContent().getFirst().getId()
        );

        assertEquals(
                customerA.getUsername(),
                result.getContent().getFirst()
                        .getUser().getUsername()
        );
    }

    @Test
    void findByIdAndUser_Username_shouldEnforceOwnership() {

        // Arrange
        String suffix = UUID.randomUUID().toString();

        User customerA = userRepository.save(
                new User(
                        "customer-a-" + suffix,
                        "test-password-hash",
                        Role.CUSTOMER
                )
        );

        User customerB = userRepository.save(
                new User(
                        "customer-b-" + suffix,
                        "test-password-hash",
                        Role.CUSTOMER
                )
        );

        Product product = productRepository.save(
                new Product(
                        "Laptop-" + suffix,
                        new BigDecimal("500.00"),
                        10,
                        "Test product",
                        "SKU-" + suffix,
                        null,
                        null,
                        null,
                        null,
                        12,
                        null
                )
        );

        Order order = orderRepository.save(
                new Order(product, 3, customerA)
        );

        entityManager.flush();
        entityManager.clear();

        // Act
        var ownOrder = orderRepository
                .findByIdAndUser_Username(
                        order.getId(),
                        customerA.getUsername()
                );

        var foreignOrder = orderRepository
                .findByIdAndUser_Username(
                        order.getId(),
                        customerB.getUsername()
                );

        // Assert
        assertTrue(ownOrder.isPresent());

        assertEquals(
                order.getId(),
                ownOrder.orElseThrow().getId()
        );

        assertTrue(foreignOrder.isEmpty());
    }


}