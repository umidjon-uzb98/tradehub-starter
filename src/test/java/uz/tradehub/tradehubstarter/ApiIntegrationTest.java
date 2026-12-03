package uz.tradehub.tradehubstarter;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.http.MediaType;
import uz.tradehub.tradehubstarter.order.Order;
import uz.tradehub.tradehubstarter.order.mapper.OrderMapper;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ApiIntegrationTest {
    @MockitoSpyBean
    private OrderMapper orderMapper;

    @Autowired
    private JwtEncoder jwtEncoder;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private static final String TEST_PASSWORD = "TestPassword123!";

    @Test
    void getProducts_shouldAllowPublicAccess() throws Exception {

        mockMvc.perform(
                        get("/api/products")
                                .accept(MediaType.APPLICATION_JSON)
                )
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON
                ))
                .andExpect(jsonPath("$.content").isArray());
    }

    @Test
    void getOrders_shouldRejectUnauthenticatedRequest()
            throws Exception {

        mockMvc.perform(
                        get("/api/orders")
                                .accept(MediaType.APPLICATION_JSON)
                )
                .andExpect(status().isUnauthorized());
    }

    @Test
    void getOrders_shouldAllowValidJwt() throws Exception {

        assertEquals(
                "tradehub_integration_test",
                jdbcTemplate.queryForObject(
                        "SELECT current_database()",
                        String.class
                )
        );

        String username = "customer-" + UUID.randomUUID();

        try {
            // Arrange
            String token = registerAndLogin(username);

            // Act & Assert
            mockMvc.perform(
                            get("/api/orders")
                                    .header(
                                            "Authorization",
                                            "Bearer " + token
                                    )
                                    .accept(MediaType.APPLICATION_JSON)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content").isArray())
                    .andExpect(jsonPath("$.totalElements").value(0));

        } finally {

            jdbcTemplate.update(
                    "DELETE FROM users WHERE username = ?",
                    username
            );
        }
    }

    @Test
    void createProduct_shouldRejectCustomer()
            throws Exception {

        assertTestDatabase();

        String username = "customer-" + UUID.randomUUID();
        String sku = "SKU-" + UUID.randomUUID();

        try {
            // Arrange
            String token = registerAndLogin(username);

            // Act & Assert
            mockMvc.perform(
                            post("/api/products")
                                    .header("Authorization", "Bearer " + token)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(productRequestBody(sku))
                    )
                    .andExpect(status().isForbidden());

            Long count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM products WHERE sku = ?",
                    Long.class,
                    sku
            );

            assertEquals(0L, count);

        } finally {
            cleanup(username, sku);
        }
    }

    @Test
    void admin_shouldCreateProductButCannotCreateOrder()
            throws Exception {

        assertTestDatabase();

        String username = "admin-" + UUID.randomUUID();
        String sku = "SKU-" + UUID.randomUUID();

        try {
            // Arrange
            String token = registerAdminAndLogin(username);

            // Create Product
            mockMvc.perform(
                            post("/api/products")
                                    .header("Authorization", "Bearer " + token)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(productRequestBody(sku))
                    )
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.sku").value(sku));

            Long productId = jdbcTemplate.queryForObject(
                    "SELECT id FROM products WHERE sku = ?",
                    Long.class,
                    sku
            );

            String orderBody = """
                {
                    "productId": %d,
                    "quantity": 3
                }
                """.formatted(productId);

            // Create Order
            mockMvc.perform(
                            post("/api/orders")
                                    .header("Authorization", "Bearer " + token)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(orderBody)
                    )
                    .andExpect(status().isForbidden());

            // Database assertions
            Integer stock = jdbcTemplate.queryForObject(
                    "SELECT stock FROM products WHERE id = ?",
                    Integer.class,
                    productId
            );

            Long orderCount = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM orders WHERE product_id = ?",
                    Long.class,
                    productId
            );

            assertEquals(10, stock);
            assertEquals(0L, orderCount);

        } finally {
            cleanup(username, sku);
        }
    }

    @Test
    void orders_shouldEnforceOwnershipAndPermissions()
            throws Exception {

        assertTestDatabase();

        String customerA = "customer-a-" + UUID.randomUUID();
        String customerB = "customer-b-" + UUID.randomUUID();
        String admin = "admin-" + UUID.randomUUID();
        String sku = "SKU-" + UUID.randomUUID();

        try {
            // Arrange
            String tokenA = registerAndLogin(customerA);
            String tokenB = registerAndLogin(customerB);
            String adminToken = registerAdminAndLogin(admin);

            mockMvc.perform(
                            post("/api/products")
                                    .header("Authorization",
                                            "Bearer " + adminToken)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(productRequestBody(sku))
                    )
                    .andExpect(status().isCreated());

            Long productId = jdbcTemplate.queryForObject(
                    "SELECT id FROM products WHERE sku = ?",
                    Long.class,
                    sku
            );

            long orderA = createOrder(tokenA, productId, 3);
            long orderB = createOrder(tokenB, productId, 2);

            assertEquals(5, readStock(productId));

            // 1. Customer A — only own orders
            mockMvc.perform(
                            get("/api/orders")
                                    .header("Authorization", "Bearer " + tokenA)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalElements").value(1))
                    .andExpect(jsonPath("$.content[0].orderId").value(orderA));

            // 2. Customer A — own order
            mockMvc.perform(
                            get("/api/orders/{id}", orderA)
                                    .header("Authorization", "Bearer " + tokenA)
                    )
                    .andExpect(status().isOk());

            // 3. Customer A — foreign order
            mockMvc.perform(
                            get("/api/orders/{id}", orderB)
                                    .header("Authorization", "Bearer " + tokenA)
                    )
                    .andExpect(status().isNotFound());

            // 4. Customer A — cancel foreign order
            mockMvc.perform(
                            patch("/api/orders/{id}/cancel", orderB)
                                    .header("Authorization", "Bearer " + tokenA)
                    )
                    .andExpect(status().isNotFound());

            // 5. Customer B — pay own order
            mockMvc.perform(
                            patch("/api/orders/{id}/pay", orderB)
                                    .header("Authorization", "Bearer " + tokenB)
                    )
                    .andExpect(status().isForbidden());

            // Rejected requests must not change the database
            assertEquals(5, readStock(productId));

            assertEquals(
                    "PENDING",
                    jdbcTemplate.queryForObject(
                            "SELECT status FROM orders WHERE id = ?",
                            String.class,
                            orderB
                    )
            );

            // 6. Admin — access any order
            mockMvc.perform(
                            get("/api/orders/{id}", orderB)
                                    .header("Authorization",
                                            "Bearer " + adminToken)
                    )
                    .andExpect(status().isOk());

            // 7. Admin — pay order
            mockMvc.perform(
                            patch("/api/orders/{id}/pay", orderB)
                                    .header("Authorization",
                                            "Bearer " + adminToken)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("PAID"));

            // 8. Customer A — cancel own order
            mockMvc.perform(
                            patch("/api/orders/{id}/cancel", orderA)
                                    .header("Authorization", "Bearer " + tokenA)
                    )
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("CANCELLED"));

            // Final database state
            assertEquals(8, readStock(productId));

            assertEquals(
                    "CANCELLED",
                    jdbcTemplate.queryForObject(
                            "SELECT status FROM orders WHERE id = ?",
                            String.class,
                            orderA
                    )
            );

            assertEquals(
                    "PAID",
                    jdbcTemplate.queryForObject(
                            "SELECT status FROM orders WHERE id = ?",
                            String.class,
                            orderB
                    )
            );

        } finally {

            cleanup(customerA, sku);

            jdbcTemplate.update(
                    "DELETE FROM users WHERE username = ?",
                    customerB
            );

            jdbcTemplate.update(
                    "DELETE FROM users WHERE username = ?",
                    admin
            );
        }
    }

    @Test
    void createOrder_shouldRejectInvalidQuantityAndInsufficientStock()
            throws Exception {

        assertTestDatabase();

        String customer = "customer-" + UUID.randomUUID();
        String admin = "admin-" + UUID.randomUUID();
        String sku = "SKU-" + UUID.randomUUID();

        try {
            // Arrange
            String customerToken = registerAndLogin(customer);
            String adminToken = registerAdminAndLogin(admin);

            Long productId = createProduct(adminToken, sku);

            // 1. Invalid quantity
            String invalidBody = """
                {
                    "productId": %d,
                    "quantity": 0
                }
                """.formatted(productId);

            mockMvc.perform(
                            post("/api/orders")
                                    .header("Authorization",
                                            "Bearer " + customerToken)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(invalidBody)
                    )
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.fieldErrors.quantity").exists());

            assertEquals(10, readStock(productId));
            assertEquals(0L, countOrders(productId));

            // 2. Insufficient stock
            String insufficientBody = """
                {
                    "productId": %d,
                    "quantity": 20
                }
                """.formatted(productId);

            mockMvc.perform(
                            post("/api/orders")
                                    .header("Authorization",
                                            "Bearer " + customerToken)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(insufficientBody)
                    )
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.status").value(409))
                    .andExpect(jsonPath("$.message").isNotEmpty());

            assertEquals(10, readStock(productId));
            assertEquals(0L, countOrders(productId));

        } finally {

            cleanup(customer, sku);

            jdbcTemplate.update(
                    "DELETE FROM users WHERE username = ?",
                    admin
            );
        }
    }

    @Test
    void createProduct_shouldRejectDuplicateProduct()
            throws Exception {

        assertTestDatabase();

        String admin = "admin-" + UUID.randomUUID();
        String sku = "SKU-" + UUID.randomUUID();

        try {
            // Arrange
            String token = registerAdminAndLogin(admin);

            Long productId = createProduct(token, sku);

            // Act & Assert
            mockMvc.perform(
                            post("/api/products")
                                    .header("Authorization", "Bearer " + token)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(productRequestBody(sku))
                    )
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.status").value(409))
                    .andExpect(jsonPath("$.message").isNotEmpty());

            Long productCount = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM products WHERE sku = ?",
                    Long.class,
                    sku
            );

            assertEquals(1L, productCount);
            assertEquals(10, readStock(productId));

        } finally {
            cleanup(admin, sku);
        }
    }

    @Test
    void jwt_shouldRejectTamperedExpiredAndWrongIssuerTokens()
            throws Exception {

        assertTestDatabase();

        String username = "customer-" + UUID.randomUUID();

        try {

            // Arrange
            String validToken = registerAndLogin(username);

            // 1. Valid JWT — positive control
            mockMvc.perform(
                            get("/api/orders")
                                    .header("Authorization",
                                            "Bearer " + validToken)
                    )
                    .andExpect(status().isOk());

            // 2. Tampered signature
            String tamperedToken =
                    tamperSignature(validToken);

            assertUnauthorized(tamperedToken);

            Instant now = Instant.now();

            // 3. Expired JWT
            String expiredToken = generateTestToken(
                    username,
                    "tradehub",
                    now.minusSeconds(1200),
                    now.minusSeconds(300)
            );

            assertUnauthorized(expiredToken);

            // 4. Invalid issuer, valid signature
            String wrongIssuerToken = generateTestToken(
                    username,
                    "another-service",
                    now,
                    now.plusSeconds(900)
            );

            assertUnauthorized(wrongIssuerToken);

        } finally {

            jdbcTemplate.update(
                    "DELETE FROM users WHERE username = ?",
                    username
            );
        }
    }

    @Test
    void order_shouldPreventConcurrentPayAndCancel()
            throws Exception {

        assertTestDatabase();

        String customer = "customer-" + UUID.randomUUID();
        String admin = "admin-" + UUID.randomUUID();
        String sku = "SKU-" + UUID.randomUUID();

        ExecutorService executor =
                Executors.newFixedThreadPool(2);

        CyclicBarrier barrier = new CyclicBarrier(2);

        try {
            // Arrange
            String customerToken = registerAndLogin(customer);
            String adminToken = registerAdminAndLogin(admin);

            Long productId = createProduct(adminToken, sku);

            long orderId = createOrder(
                    customerToken, productId, 3
            );

            assertEquals(7, readStock(productId));

            // Synchronize both transactions before commit
            doAnswer(invocation -> {

                barrier.await(10, TimeUnit.SECONDS);

                return invocation.callRealMethod();

            }).when(orderMapper).toResponse(any(Order.class));

            // Thread A — pay
            Future<Integer> payFuture = executor.submit(() ->
                    mockMvc.perform(
                                    patch("/api/orders/{id}/pay", orderId)
                                            .header("Authorization",
                                                    "Bearer " + adminToken)
                            )
                            .andReturn()
                            .getResponse()
                            .getStatus()
            );

            // Thread B — cancel
            Future<Integer> cancelFuture = executor.submit(() ->
                    mockMvc.perform(
                                    patch("/api/orders/{id}/cancel", orderId)
                                            .header("Authorization",
                                                    "Bearer " + customerToken)
                            )
                            .andReturn()
                            .getResponse()
                            .getStatus()
            );

            int payStatus = payFuture.get(30, TimeUnit.SECONDS);
            int cancelStatus = cancelFuture.get(30, TimeUnit.SECONDS);

            // Exactly one operation must succeed
            assertTrue(
                    (payStatus == 200 && cancelStatus == 409)
                            ||
                            (payStatus == 409 && cancelStatus == 200)
            );

            String finalStatus = jdbcTemplate.queryForObject(
                    "SELECT status FROM orders WHERE id = ?",
                    String.class,
                    orderId
            );

            // Verify final database consistency
            if (payStatus == 200) {

                assertEquals("PAID", finalStatus);
                assertEquals(7, readStock(productId));

            } else {

                assertEquals("CANCELLED", finalStatus);
                assertEquals(10, readStock(productId));
            }

            assertEquals(1L, countOrders(productId));

        } finally {

            executor.shutdownNow();

            assertTrue(
                    executor.awaitTermination(
                            10, TimeUnit.SECONDS
                    )
            );

            cleanup(customer, sku);

            jdbcTemplate.update(
                    "DELETE FROM users WHERE username = ?",
                    admin
            );
        }
    }

    private String registerAndLogin(String username)
            throws Exception {

        String requestBody = """
            {
                "username": "%s",
                "password": "%s"
            }
            """.formatted(username, TEST_PASSWORD);

        mockMvc.perform(
                        post("/api/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(requestBody)
                )
                .andExpect(status().isCreated());

        return login(username);
    }

    private String login(String username)
            throws Exception {

        String requestBody = """
            {
                "username": "%s",
                "password": "%s"
            }
            """.formatted(username, TEST_PASSWORD);

        String responseBody = mockMvc.perform(
                        post("/api/auth/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(requestBody)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isString())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(900))
                .andReturn()
                .getResponse()
                .getContentAsString();

        String token = JsonPath.read(
                responseBody, "$.accessToken"
        );

        assertNotNull(token);
        assertFalse(token.isBlank());

        return token;
    }
    private String registerAdminAndLogin(String username)
            throws Exception {

        registerAndLogin(username);

        int updatedRows = jdbcTemplate.update(
                "UPDATE users SET role = 'ADMIN' WHERE username = ?",
                username
        );

        assertEquals(1, updatedRows);

        return login(username);
    }

    private String productRequestBody(String sku) {

        return """
            {
                "name": "Laptop-%s",
                "price": 500.00,
                "stock": 10,
                "sku": "%s",
                "warrantyMonths": 12
            }
            """.formatted(sku, sku);
    }

    private void assertTestDatabase() {

        assertEquals(
                "tradehub_integration_test",
                jdbcTemplate.queryForObject(
                        "SELECT current_database()",
                        String.class
                )
        );
    }

    private void cleanup(String username, String sku) {

        jdbcTemplate.update(
                """
                DELETE FROM orders
                WHERE product_id IN (
                    SELECT id FROM products WHERE sku = ?
                )
                """,
                sku
        );

        jdbcTemplate.update(
                "DELETE FROM products WHERE sku = ?",
                sku
        );

        jdbcTemplate.update(
                "DELETE FROM users WHERE username = ?",
                username
        );
    }

    private long createOrder(
            String token,
            Long productId,
            int quantity
    ) throws Exception {

        String requestBody = """
            {
                "productId": %d,
                "quantity": %d
            }
            """.formatted(productId, quantity);

        String responseBody = mockMvc.perform(
                        post("/api/orders")
                                .header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(requestBody)
                )
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.quantity").value(quantity))
                .andReturn()
                .getResponse()
                .getContentAsString();

        Number orderId = JsonPath.read(
                responseBody, "$.orderId"
        );

        return orderId.longValue();
    }

    private Integer readStock(Long productId) {

        return jdbcTemplate.queryForObject(
                "SELECT stock FROM products WHERE id = ?",
                Integer.class,
                productId
        );
    }

    private Long createProduct(String token, String sku)
            throws Exception {

        mockMvc.perform(
                        post("/api/products")
                                .header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(productRequestBody(sku))
                )
                .andExpect(status().isCreated());

        return jdbcTemplate.queryForObject(
                "SELECT id FROM products WHERE sku = ?",
                Long.class,
                sku
        );
    }

    private Long countOrders(Long productId) {

        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM orders WHERE product_id = ?",
                Long.class,
                productId
        );
    }

    private void assertUnauthorized(String token)
            throws Exception {

        mockMvc.perform(
                        get("/api/orders")
                                .header("Authorization",
                                        "Bearer " + token)
                )
                .andExpect(status().isUnauthorized());
    }

    private String generateTestToken(
            String username,
            String issuer,
            Instant issuedAt,
            Instant expiresAt
    ) {

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(username)
                .issuer(issuer)
                .issuedAt(issuedAt)
                .expiresAt(expiresAt)
                .claim("roles", List.of("ROLE_CUSTOMER"))
                .build();

        JwsHeader header = JwsHeader
                .with(MacAlgorithm.HS256)
                .build();

        return jwtEncoder.encode(
                JwtEncoderParameters.from(header, claims)
        ).getTokenValue();
    }

    private String tamperSignature(String token) {

        String[] parts = token.split("\\.");

        assertEquals(3, parts.length);

        String signature = parts[2];

        char replacement =
                signature.charAt(0) == 'A' ? 'B' : 'A';

        parts[2] = replacement + signature.substring(1);

        return String.join(".", parts);
    }
}