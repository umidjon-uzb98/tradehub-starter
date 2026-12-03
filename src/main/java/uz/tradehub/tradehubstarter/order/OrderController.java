package uz.tradehub.tradehubstarter.order;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import uz.tradehub.tradehubstarter.common.dto.PageResponse;
import uz.tradehub.tradehubstarter.order.dto.OrderCreateRequest;
import uz.tradehub.tradehubstarter.order.dto.OrderResponse;


@RequiredArgsConstructor
@RestController
@RequestMapping(("/api/orders"))
public class OrderController {
    private final OrderService orderService;

    @PostMapping
    public ResponseEntity<OrderResponse> create(@Valid @RequestBody OrderCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(orderService.create(request));
    }

    @GetMapping
    public ResponseEntity<PageResponse<OrderResponse>> getAll(@PageableDefault(page = 0, size = 10, sort = "id") Pageable pageable) {
        Page<OrderResponse> all = orderService.getAll(pageable);
        PageResponse<OrderResponse> res = PageResponse.from(all);
        return ResponseEntity.ok(res);
    }

    @GetMapping("/{id}")
    public ResponseEntity<OrderResponse> getById(@PathVariable Long id) {
        return ResponseEntity.ok().body(orderService.getById(id));
    }

    @PatchMapping("/{id}/pay")
    public ResponseEntity<OrderResponse> pay(@PathVariable Long id) {
        return ResponseEntity.ok().body(orderService.pay(id));
    }

    @PatchMapping("/{id}/cancel")
    public ResponseEntity<OrderResponse> cancel(@PathVariable Long id) {
        return ResponseEntity.ok().body(orderService.cancel(id));
    }
}
