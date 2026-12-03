package uz.tradehub.tradehubstarter.product.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record ProductResponse(
        Long id,
        String name,
        BigDecimal price,
        Integer stock,
        LocalDateTime createdAt,
        String details,
        String sku,
        String color,
        BigDecimal weight,
        String brand,
        String model,
        Integer warrantyMonths,
        String country,
        BigDecimal discount
) {
}
