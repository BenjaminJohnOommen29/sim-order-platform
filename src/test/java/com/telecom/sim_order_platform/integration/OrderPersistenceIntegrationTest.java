package com.telecom.sim_order_platform.integration;

import com.telecom.sim_order_platform.config.TestcontainerConfiguration;
import com.telecom.sim_order_platform.dto.CreateOrderRequest;
import com.telecom.sim_order_platform.dto.CreateOrderResponse;
import com.telecom.sim_order_platform.dto.OrderResponse;
import com.telecom.sim_order_platform.exception.InsufficientInventoryException;
import com.telecom.sim_order_platform.exception.InvalidOrderStateTransitionException;
import com.telecom.sim_order_platform.model.OrderStatus;
import com.telecom.sim_order_platform.service.OrderService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.SQLException;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Import(TestcontainerConfiguration.class)
public class OrderPersistenceIntegrationTest {
    @Autowired
    private OrderService orderService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    /*
     * Holds the outcomes of two concurrently executed operations.
     * Each boolean indicates whether the corresponding operation
     * completed successfully.
     */
    private record ConcurrentOutcomes(
            boolean firstSucceeded,
            boolean secondSucceeded
    ) {}

    @BeforeEach
    void cleanDatabase() {
        jdbcTemplate.update("DELETE FROM inventory_reservations");//Child table should be deleted first.
        // Since Postgres enforce referential integrity
        jdbcTemplate.update("DELETE FROM sim_orders");
        //We need the inventory to be reset for each test - the initial data is being set by Flyway
        jdbcTemplate.update("""
                UPDATE sim_inventory
                SET available_quantity = 100
                WHERE sim_type = 'PHYSICAL'
                """);
        jdbcTemplate.update("""
                UPDATE sim_inventory
                SET available_quantity = 50
                WHERE sim_type = 'ESIM5'
                """);
    }


    /*
     * Verify that creating an order persists all order details
     * in PostgreSQL with the initial CREATED status.
     */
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

    /*
     * Verify that an existing order can be retrieved
     * from PostgreSQL using its order ID.
     */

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

    /*
     * Verify that retrieving a non-existent order returns
     * an empty Optional instead of throwing an exception.
     */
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

    /*
     * Verify that a successful inventory reservation deducts one SIM,
     * creates a reservation record and updates the order status
     * to INVENTORY_RESERVED.
     */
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

        // Sim_inventory table should have one sim reduced.
        Integer availableQuantity = jdbcTemplate.queryForObject(
                """
                SELECT available_quantity
                FROM sim_inventory
                WHERE sim_type = 'PHYSICAL'
                """,
                Integer.class
        );
        System.out.println("availableQuantity ben: " + availableQuantity);

        assertEquals(99, availableQuantity);

        //Checking inventory reservation table that the orderId - simtype entry is created
        Map<String, Object> reservation = jdbcTemplate.queryForMap(
                """
                SELECT order_id, sim_type, quantity
                FROM inventory_reservations
                WHERE order_id = ?
                """,
                orderId
        );

        assertEquals(orderId, reservation.get("order_id"));
        assertEquals("PHYSICAL", reservation.get("sim_type"));
        assertEquals(1, reservation.get("quantity"));
    }

    /*
     * Verify that an invalid order lifecycle transition is rejected
     * without changing the persisted order status.
     */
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

    /*
     * Verify that reservation fails when no SIMs are available,
     * without creating a reservation record or changing the
     * order status or available inventory.
     */
    @Test
    void shouldRejectReservationWhenInventoryIsInsufficient() {
        // Arrange
        jdbcTemplate.update("""
            UPDATE sim_inventory
            SET available_quantity = 0
            WHERE sim_type = 'PHYSICAL'
            """);

        CreateOrderResponse createdOrder = orderService.createOrder(
                new CreateOrderRequest(
                        "customer-123",
                        "PHYSICAL",
                        "PLAN-5G"
                )
        );

        String orderId = createdOrder.orderId();

        // Act and Assert
        assertThrows(
                InsufficientInventoryException.class,
                () -> orderService.reserveInventory(orderId)
        );

        //To verify Sim order table is untouched and not updated.
        String persistedStatus = jdbcTemplate.queryForObject(
                "SELECT status FROM sim_orders WHERE order_id = ?",
                String.class,
                orderId
        );

        assertEquals("CREATED", persistedStatus);

        //To verify sim inventor table is untouched.
        Integer availableQuantity = jdbcTemplate.queryForObject(
                """
                SELECT available_quantity
                FROM sim_inventory
                WHERE sim_type = 'PHYSICAL'
                """,
                Integer.class
        );

        assertEquals(0, availableQuantity);

        //Verify no reservation was created:
        Integer reservationCount = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM inventory_reservations
                WHERE order_id = ?
                """,
                Integer.class,
                orderId
        );

        assertEquals(0, reservationCount);

    }

    /*    Which protection are we actually testing?
          Remember that we introduced multiple layers of protection.
          Layer 1 — Domain validation
          Prevents an already reserved order from being reserved again.
          Primary protection exercised by this test
    */

    /*
     * Verify that a second reservation attempt for the same order
     * is rejected without deducting additional inventory or
     * creating a duplicate reservation record.
     */
    @Test
    void shouldPreventDuplicateInventoryReservation() {


        // Arrange
        CreateOrderResponse createdOrder = orderService.createOrder(
                new CreateOrderRequest(
                        "customer-123",
                        "PHYSICAL",
                        "PLAN-5G"
                )
        );

        String orderId = createdOrder.orderId();

        // Act - first reservation
        orderService.reserveInventory(orderId);

        // Act and Assert - duplicate reservation
        assertThrows(
                InvalidOrderStateTransitionException.class,
                () -> orderService.reserveInventory(orderId)
        );

        // Verify available inventory
        Integer availableQuantity = jdbcTemplate.queryForObject(
                """
                SELECT available_quantity
                FROM sim_inventory
                WHERE sim_type = 'PHYSICAL'
                """,
                Integer.class
        );

        assertEquals(99, availableQuantity);

        // Verify reservation count
        Integer reservationCount = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM inventory_reservations
                WHERE order_id = ?
                """,
                Integer.class,
                orderId
        );

        assertEquals(1, reservationCount);

        // Verify order status
        String persistedStatus = jdbcTemplate.queryForObject(
                "SELECT status FROM sim_orders WHERE order_id = ?",
                String.class,
                orderId
        );

        assertEquals("INVENTORY_RESERVED", persistedStatus);
    }

    /*
     * Simulate a database failure at transaction commit after
     * inventory deduction, reservation creation and order status update.
     * Verify that all three changes are rolled back atomically,
     * preserving the original database state.
     */
    @Test
    void shouldRollbackInventoryReservationWhenTransactionFails() {
        // Create an order before installing the failure trigger.
        CreateOrderResponse createdOrder = orderService.createOrder(
                new CreateOrderRequest(
                        "customer-123", "PHYSICAL", "PLAN-5G"
                )
        );

        String orderId = createdOrder.orderId();

        try {
            installReservationFailureTrigger();

            // Attempt reservation and expect the transaction to fail.
            RuntimeException exception = assertThrows(
                    RuntimeException.class,
                    () -> orderService.reserveInventory(orderId)
            );

            // Ensure the failure came from our test trigger.
            assertTrue(
                    isForcedReservationFailure(exception),
                    "Expected the test trigger to reject the commit"
            );

            // Verify that the inventory deduction was rolled back.
            Integer availableQuantity = jdbcTemplate.queryForObject("""
                SELECT available_quantity
                FROM sim_inventory
                WHERE sim_type = 'PHYSICAL'
                """, Integer.class);

            assertEquals(100, availableQuantity); // No change from initial set value

            // Verify that the reservation insert was rolled back.
            Integer reservationCount = jdbcTemplate.queryForObject("""
                SELECT COUNT(*)
                FROM inventory_reservations
                WHERE order_id = ?
                """, Integer.class, orderId);

            assertEquals(0, reservationCount); // No reservation added

            // Verify that the order status update was rolled back.
            String persistedStatus = jdbcTemplate.queryForObject("""
                SELECT status
                FROM sim_orders
                WHERE order_id = ?
                """, String.class, orderId);

            assertEquals("CREATED", persistedStatus);

        } finally {
            // Remove the trigger even if the test fails.
            removeReservationFailureTrigger();
        }
    }

    /*
     * Simulate two different orders competing concurrently for
     * the last available SIM.
     * Verify that exactly one reservation succeeds, the remaining
     * inventory is zero, only one reservation record is created
     * and the losing order remains in CREATED status.
     */
    @Test
    void shouldAllowOnlyOneReservationWhenOneSimIsAvailable() throws InterruptedException, TimeoutException {
        // Leave only one physical SIM available.
        jdbcTemplate.update("""
            UPDATE sim_inventory
            SET available_quantity = 1
            WHERE sim_type = 'PHYSICAL'
            """);

        // Create two independent orders competing for the same inventory.
        String firstOrderId = orderService.createOrder(
                new CreateOrderRequest(
                        "customer-101", "PHYSICAL", "PLAN-5G"
                )
        ).orderId();

        String secondOrderId = orderService.createOrder(
                new CreateOrderRequest(
                        "customer-102", "PHYSICAL", "PLAN-5G"
                )
        ).orderId();

        // Execute two competing inventory reservation attempts.
        ConcurrentOutcomes outcomes = runConcurrently(
                () -> orderService.reserveInventory(firstOrderId),
                () -> orderService.reserveInventory(secondOrderId),
                InsufficientInventoryException.class
        );

        boolean firstSucceeded = outcomes.firstSucceeded();
        boolean secondSucceeded = outcomes.secondSucceeded();

            // Exactly one reservation must succeed.
            assertTrue(
                    firstSucceeded != secondSucceeded,
                    "Exactly one reservation should succeed"
            );

            // Verify that the last available SIM was reserved.
            Integer availableQuantity = jdbcTemplate.queryForObject("""
                SELECT available_quantity
                FROM sim_inventory
                WHERE sim_type = 'PHYSICAL'
                """, Integer.class);

            assertEquals(0, availableQuantity);

            // Identify the order that successfully reserved inventory.
            // condition ? valueIfTrue : valueIfFalse
            String winningOrderId = firstSucceeded ? firstOrderId : secondOrderId;

            // Identify the order that failed to reserve inventory.
            String losingOrderId = firstSucceeded ? secondOrderId : firstOrderId;

            // Verify that exactly one reservation exists.
            Map<String, Object> reservation = jdbcTemplate.queryForMap("""
            SELECT order_id, sim_type, quantity
            FROM inventory_reservations
            """);

            // Verify that the reservation belongs to the winning order.
            assertEquals(winningOrderId, reservation.get("order_id"));
            assertEquals("PHYSICAL", reservation.get("sim_type"));
            assertEquals(1, reservation.get("quantity"));

            // Verify the winning order's status.
            String winningStatus = jdbcTemplate.queryForObject("""
            SELECT status
            FROM sim_orders
            WHERE order_id = ?
            """, String.class, winningOrderId);
            assertEquals("INVENTORY_RESERVED", winningStatus);

            // Verify that the losing order remains unchanged.
            String losingStatus = jdbcTemplate.queryForObject("""
            SELECT status
            FROM sim_orders
            WHERE order_id = ?
            """, String.class, losingOrderId);
            assertEquals("CREATED", losingStatus);

    }

    /*
     * Simulate two concurrent reservation attempts for the same order.
     * Verify that exactly one succeeds, the other fails with an invalid
     * state transition, only one SIM is deducted and only one
     * reservation record is created.
     */
    @Test
    void shouldPreventConcurrentDuplicateInventoryReservation()
            throws InterruptedException, TimeoutException {

        // Create one order for both reservation attempts.
        String orderId = orderService.createOrder(
                new CreateOrderRequest(
                        "customer-101", "PHYSICAL", "PLAN-5G"
                )
        ).orderId();

        // Execute two reservation attempts against the same order.
        ConcurrentOutcomes outcomes = runConcurrently(
                () -> orderService.reserveInventory(orderId),
                () -> orderService.reserveInventory(orderId),
                InvalidOrderStateTransitionException.class
        );

        boolean firstSucceeded = outcomes.firstSucceeded();
        boolean secondSucceeded = outcomes.secondSucceeded();

            // Exactly one reservation must succeed.
            assertTrue(
                    firstSucceeded != secondSucceeded,
                    "Exactly one reservation should succeed"
            );

            // Verify that inventory was deducted only once.
            Integer availableQuantity = jdbcTemplate.queryForObject("""
            SELECT available_quantity
            FROM sim_inventory
            WHERE sim_type = 'PHYSICAL'
            """, Integer.class);

            assertEquals(99, availableQuantity);

            // Verify that exactly one reservation exists for the order.
            Map<String, Object> reservation = jdbcTemplate.queryForMap("""
            SELECT order_id, sim_type, quantity
            FROM inventory_reservations
            """);

            assertEquals(orderId, reservation.get("order_id"));
            assertEquals("PHYSICAL", reservation.get("sim_type"));
            assertEquals(1, reservation.get("quantity"));

            // Verify that the order successfully transitioned.
            String status = jdbcTemplate.queryForObject("""
            SELECT status
            FROM sim_orders
            WHERE order_id = ?
            """, String.class, orderId);

            assertEquals("INVENTORY_RESERVED", status);

    }

    /*
     * Simulate concurrent reservation and rejection of the same order.
     * Verify that exactly one operation succeeds and the other fails
     * with an invalid state transition.
     *
     * If reservation wins:
     * - Order status is INVENTORY_RESERVED.
     * - Inventory is deducted by one.
     * - Exactly one reservation record exists.
     *
     * If rejection wins:
     * - Order status is REJECTED.
     * - Inventory remains unchanged.
     * - No reservation record exists.
     */
    @Test
    void shouldPreventConcurrentReservationAndRejection()
            throws InterruptedException, TimeoutException {

        // Create one order for competing lifecycle operations.
        String orderId = orderService.createOrder(
                new CreateOrderRequest(
                        "customer-101", "PHYSICAL", "PLAN-5G"
                )
        ).orderId();

        // Execute competing reservation and rejection operations.
        ConcurrentOutcomes outcomes = runConcurrently(
                () -> orderService.reserveInventory(orderId),
                () -> orderService.rejectOrder(orderId),
                InvalidOrderStateTransitionException.class
        );

        boolean reservationSucceeded = outcomes.firstSucceeded();
        boolean rejectionSucceeded = outcomes.secondSucceeded();
            // Exactly one operation must succeed.
            assertTrue(
                    reservationSucceeded != rejectionSucceeded,
                    "Exactly one operation should succeed"
            );

            String status = jdbcTemplate.queryForObject("""
            SELECT status
            FROM sim_orders
            WHERE order_id = ?
            """, String.class, orderId);

            //If reservation happened - INVENTORY_RESERVED
            //IF Rejection happened - REJECTED should be the status
            String expectedStatus = reservationSucceeded
                    ? "INVENTORY_RESERVED"
                    : "REJECTED";

            assertEquals(expectedStatus, status);

            Integer availableQuantity = jdbcTemplate.queryForObject("""
            SELECT available_quantity
            FROM sim_inventory
            WHERE sim_type = 'PHYSICAL'
            """, Integer.class);

            int expectedQuantity = reservationSucceeded ? 99 : 100;

            assertEquals(expectedQuantity, availableQuantity);

            Integer reservationCount = jdbcTemplate.queryForObject("""
            SELECT COUNT(*)
            FROM inventory_reservations
            """, Integer.class);
            //Either reservation happened and rejection got failed = 1
            //Or Rejection happened and reservation failed = 0
            int expectedReservationCount = reservationSucceeded ? 1 : 0;
            assertEquals(expectedReservationCount, reservationCount);

            // Verify the reservation details if reservation succeeds.
            if (reservationSucceeded) {
                Map<String, Object> reservation = jdbcTemplate.queryForMap("""
            SELECT order_id, sim_type, quantity
            FROM inventory_reservations
            """);

                assertEquals(orderId, reservation.get("order_id"));
                assertEquals("PHYSICAL", reservation.get("sim_type"));
                assertEquals(1, reservation.get("quantity"));
            }
    }

    //-----------------HELPER Functions-------------------------------------//
    private void installReservationFailureTrigger() {

        // Create a function that deliberately fails the transaction.
        // Verify the pending database changes before forcing a failure.
        jdbcTemplate.execute("""
        CREATE FUNCTION fail_reservation_for_test()
        RETURNS TRIGGER
        LANGUAGE plpgsql
        AS $$
        BEGIN
            IF NOT EXISTS (
                SELECT 1 FROM sim_inventory
                WHERE sim_type = NEW.sim_type
                AND available_quantity = 99
            ) OR NOT EXISTS (
                SELECT 1 FROM sim_orders
                WHERE order_id = NEW.order_id
                AND status = 'INVENTORY_RESERVED'
            ) THEN
                RAISE EXCEPTION 'Expected reservation changes are missing';
            END IF;

            RAISE EXCEPTION 'Forced reservation failure for test';
        END;
        $$;
        """);

        // Execute the failure function at commit time, not during the insert.
        jdbcTemplate.execute("""
            CREATE CONSTRAINT TRIGGER reservation_failure_trigger
            AFTER INSERT ON inventory_reservations
            DEFERRABLE INITIALLY DEFERRED
            FOR EACH ROW
            EXECUTE FUNCTION fail_reservation_for_test();
            """);
    }

    private void removeReservationFailureTrigger() {

        // Remove the trigger so future reservations can succeed.
        jdbcTemplate.execute("""
            DROP TRIGGER IF EXISTS reservation_failure_trigger
            ON inventory_reservations
            """);

        // Remove the temporary test function.
        jdbcTemplate.execute("""
            DROP FUNCTION IF EXISTS fail_reservation_for_test()
            """);
    }

    private boolean isForcedReservationFailure(Throwable exception) {
        // Search the exception chain for our PostgreSQL failure.
        Throwable cause = exception;

        while (cause != null) {
            if (cause instanceof SQLException sqlException
                    && "P0001".equals(sqlException.getSQLState())
                    && sqlException.getMessage() != null
                    && sqlException.getMessage().contains(
                    "Forced reservation failure for test")) {
                return true;
            }

            cause = cause.getCause();
        }

        return false;
    }

    /* "? extends Throwable" = Upper bounded wildcard in Java generics
        Allows to pass any subclass of Throwable
        Custom Exception -> RunTimeException -> Exception -> Throwable
     */
    private boolean operationSucceeded(
            Future<Optional<OrderResponse>> attempt,Class<? extends Throwable> expectedException)
            throws InterruptedException, TimeoutException {

        try {
            // Wait for the reservation result.
            Optional<OrderResponse> response =
                    attempt.get(10, TimeUnit.SECONDS); //Get is called which awaits for response.

            // Verify that a successful response is present.
            assertTrue(response.isPresent());

            return true;

        } catch (ExecutionException exception) {
            // Verify that the reservation failed for the expected reason.
            assertInstanceOf(
                    expectedException,
                    exception.getCause()
            );

            return false;
        }
    }

    private Future<Optional<OrderResponse>> submitConcurrentAttempt(
            ExecutorService executorService,
            CountDownLatch readyLatch,
            CountDownLatch startLatch,
            Callable<Optional<OrderResponse>> operation) {

        return executorService.submit(() -> {
            // Signal that the worker is ready.
            readyLatch.countDown();

            // Wait for the starting signal.
            if (!startLatch.await(10, TimeUnit.SECONDS)) {
                throw new IllegalStateException(
                        "Timed out waiting for start signal");
            }

            // Execute the supplied operation.
            return operation.call(); //Callable is used instead of Runnable because we need respond value.
        });
    }

    /*
     * Executes two operations concurrently using coordinated worker
     * threads, validates any expected business exceptions and
     * returns both operation outcomes.
     *
     * Ensures that worker threads are cleaned up after execution.
     */
    private ConcurrentOutcomes runConcurrently(
            Callable<Optional<OrderResponse>> firstOperation,
            Callable<Optional<OrderResponse>> secondOperation,
            Class<? extends Throwable> expectedException)
            throws InterruptedException, TimeoutException {

        ExecutorService executorService = Executors.newFixedThreadPool(2);
        CountDownLatch readyLatch = new CountDownLatch(2);
        CountDownLatch startLatch = new CountDownLatch(1);

        try {
            Future<Optional<OrderResponse>> firstAttempt =
                    submitConcurrentAttempt(
                            executorService,
                            readyLatch,
                            startLatch,
                            firstOperation
                    );

            Future<Optional<OrderResponse>> secondAttempt =
                    submitConcurrentAttempt(
                            executorService,
                            readyLatch,
                            startLatch,
                            secondOperation
                    );

            assertTrue(
                    readyLatch.await(10, TimeUnit.SECONDS),
                    "Workers did not become ready in time"
            );

            startLatch.countDown();

            boolean firstSucceeded =
                    operationSucceeded(firstAttempt, expectedException);

            boolean secondSucceeded =
                    operationSucceeded(secondAttempt, expectedException);

            return new ConcurrentOutcomes(
                    firstSucceeded,
                    secondSucceeded
            );

        } finally {
            startLatch.countDown();
            executorService.shutdownNow();

            assertTrue(
                    executorService.awaitTermination(10, TimeUnit.SECONDS),
                    "Worker threads did not terminate in time"
            );
        }
    }

}
