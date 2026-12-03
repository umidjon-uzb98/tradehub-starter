package uz.tradehub.tradehubstarter.product.dto;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record ProductCreateRequest(
        @NotBlank
        @Size(max = 255)
        String name,
        @NotNull
        @PositiveOrZero
        BigDecimal price,
        @NotNull
        @PositiveOrZero
        Integer stock,
        @Size(max = 500)
        String details,
        @NotBlank
        @Size(max = 50)
        String sku,
        @Size(max = 50)
        String color,
        @PositiveOrZero
        BigDecimal weight,
        @Size(max = 100)
        String brand,
        @Size(max = 100)
        String model,
        @NotNull
        @PositiveOrZero
        Integer warrantyMonths,
        @Size(max = 100)
        String country
) {
}
