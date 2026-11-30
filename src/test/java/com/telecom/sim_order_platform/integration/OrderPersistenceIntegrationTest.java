package com.telecom.sim_order_platform.integration;

import com.telecom.sim_order_platform.config.TestcontainerConfiguration;
import com.telecom.sim_order_platform.dto.CreateOrderRequest;
import com.telecom.sim_order_platform.dto.CreateOrderResponse;
import com.telecom.sim_order_platform.dto.OrderResponse;
import com.telecom.sim_order_platform.exception.InvalidOrderStateTransitionException;
import com.telecom.sim_order_platform.model.OrderStatus;
import com.telecom.sim_order_platform.service.OrderService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Import(TestcontainerConfiguration.class)
public class OrderPersistenceIntegrationTest {
    @Autowired
    private OrderService orderService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void cleanDatabase() {
        jdbcTemplate.update("DELETE FROM sim_orders");
    }


    @Test
    void shouldCreateAndPersistOrder() {
        // Arrange
        CreateOrderRequest request = new CreateOrderRequest(
                "customer-101",
                "PHYSICAL",
                "PLAN-5G"
        );

        // Act
        CreateOrderResponse response = orderService.createOrder(request);

        // Assert
        assertNotNull(response.orderId());

        //Column name -> Column value
        //Object is because It can be different data types
        Map<String, Object> persistedOrder = jdbcTemplate.queryForMap(
                "SELECT * FROM sim_orders WHERE order_id = ?",
                response.orderId()
        );

        assertEquals(response.orderId(), persistedOrder.get("order_id"));
        assertEquals(request.customerId(), persistedOrder.get("customer_id"));
        assertEquals(request.simType(), persistedOrder.get("sim_type"));
        assertEquals(request.planCode(), persistedOrder.get("plan_code"));
        assertEquals("CREATED", persistedOrder.get("status"));
    }

    @Test
    void shouldRetrieveExistingOrder() {
        // Arrange
        CreateOrderRequest request = new CreateOrderRequest(
                "customer-102",
                "PHYSICAL",
                "PLAN-5G"
        );

        CreateOrderResponse createdOrder =
                orderService.createOrder(request);

        // Act
        Optional<OrderResponse> result =
                orderService.getOrderById(createdOrder.orderId());

        // Assert
        assertTrue(result.isPresent());

        OrderResponse retrievedOrder = result.get();
        System.out.println("Retrieved Order: " + retrievedOrder);

        assertEquals(createdOrder.orderId(), retrievedOrder.orderId());
        assertEquals(request.customerId(), retrievedOrder.customerId());
        assertEquals(request.simType(), retrievedOrder.simType());
        assertEquals(request.planCode(), retrievedOrder.planCode());
        assertEquals(OrderStatus.CREATED, retrievedOrder.status());
    }

    @Test
    void shouldReturnEmptyWhenOrderDoesNotExist() {
        // Arrange
        String nonexistentOrderId = UUID.randomUUID().toString();

        // Act
        Optional<OrderResponse> result =
                orderService.getOrderById(nonexistentOrderId);

        // Assert
        assertTrue(result.isEmpty());
    }

    @Test
    void shouldReserveInventoryAndPersistUpdatedStatus() {
        // Arrange
        CreateOrderRequest request = new CreateOrderRequest(
                "customer-103",
                "PHYSICAL",
                "PLAN-5G"
        );

        CreateOrderResponse createdOrder =
                orderService.createOrder(request);

        String orderId = createdOrder.orderId();

        // Act
        Optional<OrderResponse> result =
                orderService.reserveInventory(orderId);

        // Assert
        assertTrue(result.isPresent());
        assertEquals(
                OrderStatus.INVENTORY_RESERVED,
                result.get().status()
        );

        String persistedStatus = jdbcTemplate.queryForObject(
                "SELECT status FROM sim_orders WHERE order_id = ?",
                String.class,
                orderId
        );

        assertEquals("INVENTORY_RESERVED", persistedStatus);
    }

    @Test
    void shouldRejectInvalidTransitionAndPreservePersistedStatus() {
        // Arrange
        CreateOrderRequest request = new CreateOrderRequest(
                "customer-104",
                "PHYSICAL",
                "PLAN-5G"
        );

        CreateOrderResponse createdOrder =
                orderService.createOrder(request);

        String orderId = createdOrder.orderId();

        orderService.reserveInventory(orderId);

        // Act & Assert
        assertThrows(
                InvalidOrderStateTransitionException.class,
                () -> orderService.reserveInventory(orderId)
        );

        String persistedStatus = jdbcTemplate.queryForObject(
                "SELECT status FROM sim_orders WHERE order_id = ?",
                String.class,
                orderId
        );

        assertEquals("INVENTORY_RESERVED", persistedStatus);
    }

}
