package uz.tradehub.tradehubstarter.order.mapper;

import jakarta.validation.constraints.NotNull;
import org.springframework.stereotype.Component;
import uz.tradehub.tradehubstarter.order.Order;
import uz.tradehub.tradehubstarter.order.dto.OrderResponse;

@Component
public class OrderMapper {
    public OrderResponse toResponse(Order order) {
        return new OrderResponse(
                order.getId(),
                order.getProduct().getId(),
                order.getProduct().getName(),
                order.getQuantity(),
                order.getTotalPrice(),
                order.getStatus(),
                order.getCreatedAt()
        );
    }
}
