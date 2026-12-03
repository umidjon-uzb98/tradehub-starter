package uz.tradehub.tradehubstarter.product;

import jakarta.persistence.*;
import lombok.Getter;
import org.hibernate.annotations.CreationTimestamp;
import uz.tradehub.tradehubstarter.exception.InsufficientStockException;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Entity
@Table(name = "products")
public class Product {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(unique = true, nullable = false)
    private String name;
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal price;
    @Column(nullable = false)
    private Integer stock;
    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;
    @Column(length = 500)
    private String details;
    @Column(unique = true, length = 50, nullable = false)
    private String sku;
    @Column(length = 50)
    private String color;
    @Column(precision = 10, scale = 2)
    private BigDecimal weight;
    @Column(length = 100)
    private String brand;
    @Column(length = 100)
    private String model;
    @Column(nullable = false)
    private Integer warrantyMonths;
    @Column(length = 100)
    private String country;
    @Column(precision = 5, scale = 2)
    private BigDecimal discount;

    @Version
    @Column(nullable = false)
    private Long version;
    protected Product() {
    }

    public Product(String name, BigDecimal price, Integer stock, String details, String sku,
                   String color, BigDecimal weight, String brand, String model, Integer warrantyMonths, String country) {

        validateFields(name, price, stock, sku, weight, warrantyMonths);

        this.name = name;
        this.price = price;
        this.stock = stock;
        this.details = details;
        this.sku = sku;
        this.color = color;
        this.weight = weight;
        this.brand = brand;
        this.model = model;
        this.warrantyMonths = warrantyMonths;
        this.country = country;
        this.discount = BigDecimal.ZERO;
    }

    public void decreaseStock(int quantity) {
        if (quantity <= 0) throw  new IllegalArgumentException();
        if (this.stock < quantity) throw new InsufficientStockException("Insufficient stock");
        this.stock -= quantity;
    }

    public void increaseStock(int quantity) {
        if (quantity <= 0) throw  new IllegalArgumentException();
        this.stock += quantity;
    }

    public void update(String name, BigDecimal price, Integer stock, String details, String sku,
                       String color, BigDecimal weight, String brand, String model, Integer warrantyMonths, String country) {

        validateFields(name, price, stock, sku, weight, warrantyMonths);

        this.name = name;
        this.price = price;
        this.stock = stock;
        this.details = details;
        this.sku = sku;
        this.color = color;
        this.weight = weight;
        this.brand = brand;
        this.model = model;
        this.warrantyMonths = warrantyMonths;
        this.country = country;
    }

    private static void validateFields(String name, BigDecimal price, Integer stock, String sku, BigDecimal weight, Integer warrantyMonths) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Name is required");
        }
        if (name.length() > 255) {
            throw new IllegalArgumentException("Name is too long");
        }
        if (sku == null || sku.isBlank()) {
            throw new IllegalArgumentException("sku is required");
        }
        if (sku.length() > 50) {
            throw new IllegalArgumentException("sku is too long");
        }
        if (price == null || price.signum() < 0) {
            throw new IllegalArgumentException("Invalid price");
        }
        if (stock == null || stock < 0) {
            throw new IllegalArgumentException("Invalid stock");
        }
        if (weight != null && weight.signum() < 0) {
            throw new IllegalArgumentException("Invalid weight");
        }
        if (warrantyMonths == null || warrantyMonths < 0) {
            throw new IllegalArgumentException("Invalid warrantyMonths");
        }
    }
}
