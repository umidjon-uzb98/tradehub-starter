package uz.tradehub.tradehubstarter.order;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import uz.tradehub.tradehubstarter.exception.InsufficientStockException;
import uz.tradehub.tradehubstarter.exception.InvalidOrderStatusException;
import uz.tradehub.tradehubstarter.exception.OrderNotFoundException;
import uz.tradehub.tradehubstarter.exception.ProductNotFoundException;
import uz.tradehub.tradehubstarter.order.dto.OrderCreateRequest;
import uz.tradehub.tradehubstarter.order.dto.OrderResponse;
import uz.tradehub.tradehubstarter.order.mapper.OrderMapper;
import uz.tradehub.tradehubstarter.product.Product;
import uz.tradehub.tradehubstarter.product.ProductRepository;
import uz.tradehub.tradehubstarter.user.Role;
import uz.tradehub.tradehubstarter.user.User;
import uz.tradehub.tradehubstarter.user.UserRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private OrderMapper orderMapper;

    @InjectMocks
    private OrderService orderService;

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

        var authentication =
                new UsernamePasswordAuthenticationToken(
                        "customer1",
                        null,
                        List.of(
                                new SimpleGrantedAuthority("ROLE_CUSTOMER")
                        )
                );

        SecurityContextHolder.getContext()
                .setAuthentication(authentication);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void cancel_shouldCancelOwnOrderAndRestoreStock() {

        // Arrange
        when(orderRepository.findByIdAndUser_Username(
                1L, "customer1"
        )).thenReturn(Optional.of(order));

        OrderResponse expectedResponse =
                mock(OrderResponse.class);

        when(orderMapper.toResponse(order))
                .thenReturn(expectedResponse);

        // Act
        OrderResponse response = orderService.cancel(1L);

        // Assert
        assertEquals(OrderStatus.CANCELLED, order.getStatus());
        assertEquals(13, product.getStock());
        assertSame(expectedResponse, response);

        verify(orderRepository)
                .findByIdAndUser_Username(1L, "customer1");

        verify(orderMapper).toResponse(order);
    }

    @Test
    void cancel_shouldRejectOtherUsersOrder() {

        // Arrange
        when(orderRepository.findByIdAndUser_Username(
                2L, "customer1"
        )).thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(
                OrderNotFoundException.class,
                () -> orderService.cancel(2L)
        );

        verify(orderRepository)
                .findByIdAndUser_Username(2L, "customer1");

        verify(orderRepository, never())
                .findByIdWithProduct(anyLong());

        verifyNoInteractions(orderMapper);
    }

    @Test
    void cancel_shouldRejectPaidOrder() {

        // Arrange
        order.pay();

        when(orderRepository.findByIdAndUser_Username(
                1L, "customer1"
        )).thenReturn(Optional.of(order));

        // Act & Assert
        assertThrows(
                InvalidOrderStatusException.class,
                () -> orderService.cancel(1L)
        );

        assertEquals(OrderStatus.PAID, order.getStatus());
        assertEquals(10, product.getStock());

        verifyNoInteractions(orderMapper);
    }

    @Test
    void create_shouldCreateOrderAndDecreaseStock() {

        // Arrange
        OrderCreateRequest request =
                new OrderCreateRequest(1L, 3);

        when(userRepository.findByUsername("customer1"))
                .thenReturn(Optional.of(user));

        when(productRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(product));

        when(orderRepository.save(any(Order.class)))
                .thenAnswer(invocation ->
                        invocation.getArgument(0));

        OrderResponse expectedResponse =
                mock(OrderResponse.class);

        when(orderMapper.toResponse(any(Order.class)))
                .thenReturn(expectedResponse);

        // Act
        OrderResponse response = orderService.create(request);

        // Assert
        ArgumentCaptor<Order> captor =
                ArgumentCaptor.forClass(Order.class);

        verify(orderRepository).save(captor.capture());

        Order savedOrder = captor.getValue();

        assertEquals(7, product.getStock());
        assertEquals(3, savedOrder.getQuantity());
        assertEquals(new BigDecimal("1500.00"),
                savedOrder.getTotalPrice());

        assertEquals(OrderStatus.PENDING,
                savedOrder.getStatus());

        assertSame(user, savedOrder.getUser());
        assertSame(product, savedOrder.getProduct());
        assertSame(expectedResponse, response);

        verify(orderMapper).toResponse(savedOrder);
    }

    @Test
    void create_shouldRejectMissingProduct() {

        // Arrange
        OrderCreateRequest request =
                new OrderCreateRequest(999L, 3);

        when(userRepository.findByUsername("customer1"))
                .thenReturn(Optional.of(user));

        when(productRepository.findByIdForUpdate(999L))
                .thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(
                ProductNotFoundException.class,
                () -> orderService.create(request)
        );

        verifyNoInteractions(orderRepository);
        verifyNoInteractions(orderMapper);
    }

    @Test
    void create_shouldRejectInsufficientStock() {

        // Arrange
        OrderCreateRequest request =
                new OrderCreateRequest(1L, 20);

        when(userRepository.findByUsername("customer1"))
                .thenReturn(Optional.of(user));

        when(productRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(product));

        // Act & Assert
        assertThrows(
                InsufficientStockException.class,
                () -> orderService.create(request)
        );

        assertEquals(10, product.getStock());

        verify(orderRepository, never())
                .save(any(Order.class));

        verifyNoInteractions(orderMapper);
    }

    @Test
    void getAll_shouldReturnOnlyCustomerOrders() {

        // Arrange
        Pageable pageable = PageRequest.of(0, 10);

        Page<Order> orderPage = new PageImpl<>(
                List.of(order), pageable, 1
        );

        when(orderRepository.findByUser_Username(
                "customer1", pageable
        )).thenReturn(orderPage);

        OrderResponse expectedResponse =
                mock(OrderResponse.class);

        when(orderMapper.toResponse(order))
                .thenReturn(expectedResponse);

        // Act
        Page<OrderResponse> response =
                orderService.getAll(pageable);

        // Assert
        assertEquals(1, response.getTotalElements());
        assertSame(expectedResponse, response.getContent().getFirst());

        verify(orderRepository)
                .findByUser_Username("customer1", pageable);

        verify(orderRepository, never())
                .findAll(any(Pageable.class));
    }

    @Test
    void getAll_shouldReturnAllOrdersForAdmin() {

        // Arrange
        var authentication =
                new UsernamePasswordAuthenticationToken(
                        "admin1",
                        null,
                        List.of(
                                new SimpleGrantedAuthority("ROLE_ADMIN")
                        )
                );

        SecurityContextHolder.getContext()
                .setAuthentication(authentication);

        Pageable pageable = PageRequest.of(0, 10);

        Page<Order> orderPage = new PageImpl<>(
                List.of(order), pageable, 1
        );

        when(orderRepository.findAll(pageable))
                .thenReturn(orderPage);

        OrderResponse expectedResponse =
                mock(OrderResponse.class);

        when(orderMapper.toResponse(order))
                .thenReturn(expectedResponse);

        // Act
        Page<OrderResponse> response =
                orderService.getAll(pageable);

        // Assert
        assertEquals(1, response.getTotalElements());
        assertSame(expectedResponse, response.getContent().getFirst());

        verify(orderRepository).findAll(pageable);

        verify(orderRepository, never())
                .findByUser_Username(
                        anyString(), any(Pageable.class)
                );
    }

}