package uz.tradehub.tradehubstarter.order.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record OrderCreateRequest(
        @NotNull
        @Positive
        Long productId,
        @NotNull
        @Positive
        Integer quantity) {
}
