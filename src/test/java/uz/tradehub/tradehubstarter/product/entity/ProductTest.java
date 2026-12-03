package uz.tradehub.tradehubstarter.product.entity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import uz.tradehub.tradehubstarter.exception.InsufficientStockException;
import uz.tradehub.tradehubstarter.product.Product;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class ProductTest {

    private Product product;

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
    }

    @Test
    void decreaseStock_shouldDecreaseStock() {
        product.decreaseStock(3);

        assertEquals(7, product.getStock());
    }

    @Test
    void increaseStock_shouldIncreaseStock() {
        product.increaseStock(5);

        assertEquals(15, product.getStock());
    }

    @Test
    void decreaseStock_shouldThrowException_whenStockIsInsufficient() {
        assertThrows(
                InsufficientStockException.class,
                () -> product.decreaseStock(20)
        );

        assertEquals(10, product.getStock());
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, -5})
    void decreaseStock_shouldRejectInvalidQuantity(int quantity) {

        assertThrows(
                IllegalArgumentException.class,
                () -> product.decreaseStock(quantity)
        );

        assertEquals(10, product.getStock());
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, -5})
    void increaseStock_shouldRejectInvalidQuantity(int quantity) {
        assertThrows(
                IllegalArgumentException.class,
                () -> product.increaseStock(quantity)
        );

        assertEquals(10, product.getStock());
    }

    @Test
    void decreaseStock_shouldAllowExactStockQuantity() {

        product.decreaseStock(10);

        assertEquals(0, product.getStock());
    }
}