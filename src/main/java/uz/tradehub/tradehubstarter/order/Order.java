package uz.tradehub.tradehubstarter.order;

import jakarta.persistence.*;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import org.hibernate.annotations.CreationTimestamp;
import uz.tradehub.tradehubstarter.exception.InvalidOrderStatusException;
import uz.tradehub.tradehubstarter.product.Product;
import uz.tradehub.tradehubstarter.user.User;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Entity
@Table(name = "orders")
public class Order {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "user_id", nullable = true)
    private User user;

    @Column(nullable = false, length = 20)
    @Enumerated(EnumType.STRING)
    private OrderStatus status;

    @Column(nullable = false)
    @Positive
    private Integer quantity;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal totalPrice;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Version
    private Long version;

    protected Order() {
    }

    public Order(Product product, Integer quantity, User user) {
        if (product == null) throw new IllegalArgumentException("product cannot be null");
        if (quantity == null || quantity <= 0) throw new IllegalArgumentException("quantity cannot be negative");
        if (user == null) throw new IllegalArgumentException("user cannot be null");

        this.user = user;
        this.product = product;
        this.quantity = quantity;
        this.totalPrice = product.getPrice().multiply(BigDecimal.valueOf(quantity));
        this.status = OrderStatus.PENDING;
    }


    public void pay() {
        if (status != OrderStatus.PENDING)
            throw new InvalidOrderStatusException("order is in wrong state");
        this.status = OrderStatus.PAID;
    }

    public void cancel() {
        if (status != OrderStatus.PENDING)
            throw new InvalidOrderStatusException("order is in wrong state");
        this.status = OrderStatus.CANCELLED;
    }


}
