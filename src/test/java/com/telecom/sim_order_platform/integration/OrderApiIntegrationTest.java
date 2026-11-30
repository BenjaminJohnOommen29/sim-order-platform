package com.telecom.sim_order_platform.integration;


import com.jayway.jsonpath.JsonPath;
import com.telecom.sim_order_platform.config.TestcontainerConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Map;

//static - helps to access a static method or field without specifying its class name.
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest //loads full application context
@AutoConfigureMockMvc /// configures and registers MockMvc as a Spring bean
@Import(TestcontainerConfiguration.class) //provides real test database
public class OrderApiIntegrationTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate; //This is to verify in test that the actions by MockMVC ->
    // -> Controller -> OrderService -> Repository worked and actually reached postgres db.

    @BeforeEach
    void cleanDatabase() {
        jdbcTemplate.update("DELETE FROM sim_orders");
    }

    @Test
    void shouldCreateAndPersistOrderThroughApi() throws Exception {

        String requestBody = """ 
            {
                "customerId": "customer-101",
                "simType": "PHYSICAL",
                "planCode": "PLAN-5G"
            }
            """; //This is Text blocks - 3 double quotes from Java 15

        MvcResult result = mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.orderId").isNotEmpty())
                .andExpect(jsonPath("$.status").value("CREATED"))
                .andReturn();

        String responseBody = result.getResponse().getContentAsString();
        String orderId = JsonPath.read(responseBody, "$.orderId");
        /*
        I have chosen JsonPath because we only need one property from the response. Deserializing the entire response into a DTO is unnecessary here.
        The trade-off is that JSONPath expressions are strings, so incorrect property names are detected at runtime rather than compile time.
        Other option is Jackson - to deserialize JSON into Java objects.
         */

        //Query from database
        Map<String, Object> persistedOrder = jdbcTemplate.queryForMap( //One row containing multiple columns
                "SELECT * FROM sim_orders WHERE order_id = ?",
                orderId
        );

        assertEquals(orderId, persistedOrder.get("order_id"));
        assertEquals("customer-101", persistedOrder.get("customer_id"));
        assertEquals("PHYSICAL", persistedOrder.get("sim_type"));
        assertEquals("PLAN-5G", persistedOrder.get("plan_code"));
        assertEquals("CREATED", persistedOrder.get("status"));
    }

    @Test
    void shouldRetrieveExistingOrderThroughApi() throws Exception {

        String orderId = createTestOrder("customer-102");

        mockMvc.perform(get("/api/orders/{orderId}", orderId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderId").value(orderId))
                .andExpect(jsonPath("$.customerId").value("customer-102"))
                .andExpect(jsonPath("$.simType").value("PHYSICAL"))
                .andExpect(jsonPath("$.planCode").value("PLAN-5G"))
                .andExpect(jsonPath("$.status").value("CREATED"));
    }

    @Test
    void shouldRejectInvalidRequestWithoutPersistingOrder() throws Exception {

        String requestBody = """
            {
                "customerId": "",
                "simType": "PHYSICAL",
                "planCode": "PLAN-5G"
            }
            """;

        mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isBadRequest());

        Long orderCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sim_orders",
                Long.class
        );

        assertEquals(0L, orderCount); //0L since it is Long
    }

    @Test
    void shouldRejectInvalidTransitionAndPreserveOrderState() throws Exception {

        String orderId = createTestOrder("customer-103");

        mockMvc.perform(post("/api/orders/{orderId}/activate", orderId))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error")
                        .value("INVALID_ORDER_STATE_TRANSITION"));
        // Only DISPATCHED status can be moved to ACTIVATED

        String persistedStatus = jdbcTemplate.queryForObject(
                "SELECT status FROM sim_orders WHERE order_id = ?",
                String.class,
                orderId
        );

        assertEquals("CREATED", persistedStatus);
    }


    private String createTestOrder(String customerId) throws Exception {

        String requestBody = """
            {
                "customerId": "%s",
                "simType": "PHYSICAL",
                "planCode": "PLAN-5G"
            }
            """.formatted(customerId); //String formatting - Dynamically get this customer id to $s

        MvcResult result = mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated())
                .andReturn();

        return JsonPath.read(
                result.getResponse().getContentAsString(),
                "$.orderId"
        );
    }

}
