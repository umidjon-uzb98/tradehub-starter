package uz.tradehub.tradehubstarter.order;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.tradehub.tradehubstarter.exception.OrderNotFoundException;
import uz.tradehub.tradehubstarter.exception.ProductNotFoundException;
import uz.tradehub.tradehubstarter.order.dto.OrderCreateRequest;
import uz.tradehub.tradehubstarter.order.dto.OrderResponse;
import uz.tradehub.tradehubstarter.order.mapper.OrderMapper;
import uz.tradehub.tradehubstarter.product.Product;
import uz.tradehub.tradehubstarter.product.ProductRepository;
import uz.tradehub.tradehubstarter.user.User;
import uz.tradehub.tradehubstarter.user.UserRepository;

@RequiredArgsConstructor
@Service
public class OrderService {
    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final OrderMapper orderMapper;
    private final UserRepository userRepository;


    @Transactional
    public OrderResponse create(OrderCreateRequest request) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        String username = authentication.getName();
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException(username));

        Product product = productRepository.findByIdForUpdate(request.productId())
                .orElseThrow(() -> new ProductNotFoundException(request.productId()));
        product.decreaseStock(request.quantity());

        Order order = new Order(product, request.quantity(), user);
        Order save = orderRepository.save(order);
        return orderMapper.toResponse(save);
    }

    @Transactional(readOnly = true)
    public Page<OrderResponse> getAll(Pageable pageable) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (!isAdmin(authentication)) {
            String username = authentication.getName();
            return orderRepository.findByUser_Username(username, pageable).map(orderMapper::toResponse);
        } else {
            return orderRepository.findAll(pageable).map(orderMapper::toResponse);
        }
    }

    @Transactional(readOnly = true)
    public OrderResponse getById(Long id) {
        Order order = findAccessibleOrder(id);
        return orderMapper.toResponse(order);
    }

    @Transactional
    public OrderResponse pay(Long id) {
        Order order = orderRepository.findByIdWithProduct(id)
                .orElseThrow(() -> new OrderNotFoundException(id));
        order.pay();
        return orderMapper.toResponse(order);
    }


    @Transactional
    public OrderResponse cancel(Long id) {
        Order order = findAccessibleOrder(id);

        order.cancel();
        Product product = order.getProduct();
        product.increaseStock(order.getQuantity());
        return orderMapper.toResponse(order);
    }

    private Order findAccessibleOrder(Long id) {
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (isAdmin(authentication)) {
            return orderRepository.findByIdWithProduct(id)
                    .orElseThrow(() -> new OrderNotFoundException(id));
        }

        return orderRepository
                .findByIdAndUser_Username(id, authentication.getName())
                .orElseThrow(() -> new OrderNotFoundException(id));
    }

    private boolean isAdmin(Authentication authentication) {
        return authentication.getAuthorities()
                .stream()
                .anyMatch(authority ->
                        "ROLE_ADMIN".equals(authority.getAuthority()));
    }

}
