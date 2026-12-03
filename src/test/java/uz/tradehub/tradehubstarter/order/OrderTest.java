package uz.tradehub.tradehubstarter.order;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import uz.tradehub.tradehubstarter.exception.InvalidOrderStatusException;
import uz.tradehub.tradehubstarter.product.Product;
import uz.tradehub.tradehubstarter.user.Role;
import uz.tradehub.tradehubstarter.user.User;

import java.math.BigDecimal;

class OrderTest {

    private Product product;
    private User user;
    private Order order;

    @BeforeEach
    void setUp() {
        product = new Product(
                "Laptop",
                new BigDecimal("500.00"),
                10,
                "Test product",
                "TEST-001",
                null,
                null,
                null,
                null,
                12,
                null
        );

        user = new User(
                "customer1",
                "test-password-hash",
                Role.CUSTOMER
        );

        order = new Order(product, 3, user);
    }

    @Test
    void createOrder_shouldInitializeCorrectly() {
        assertEquals(OrderStatus.PENDING, order.getStatus());
        assertEquals(new BigDecimal("1500.00"), order.getTotalPrice());
        assertEquals(3, order.getQuantity());
        assertSame(user, order.getUser());
    }

    @Test
    void pay_shouldChangeStatusToPaid() {
        order.pay();

        assertEquals(OrderStatus.PAID, order.getStatus());
    }

    @Test
    void cancel_shouldChangeStatusToCancelled() {
        order.cancel();

        assertEquals(OrderStatus.CANCELLED, order.getStatus());
    }

    @Test
    void cancel_shouldRejectPaidOrder() {
        order.pay();

        assertThrows(
                InvalidOrderStatusException.class,
                () -> order.cancel()
        );

        assertEquals(OrderStatus.PAID, order.getStatus());
    }

    @Test
    void pay_shouldRejectCancelledOrder() {
        order.cancel();

        assertThrows(
                InvalidOrderStatusException.class,
                () -> order.pay()
        );

        assertEquals(OrderStatus.CANCELLED, order.getStatus());
    }

    @Test
    void createOrder_shouldRejectInvalidQuantity() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new Order(product, 0, user)
        );
    }

    @Test
    void createOrder_shouldRejectNullUser() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new Order(product, 3, null)
        );
    }
}