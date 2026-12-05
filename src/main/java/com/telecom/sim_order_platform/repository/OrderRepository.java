package com.telecom.sim_order_platform.repository;

import com.telecom.sim_order_platform.model.SimOrder;

import java.util.Optional;

/* D in SOLID - Dependency Inversion Principle - High Level and low level modules should depend on abstractions.
   High Level = OrderService - contains business logic
   Low level = InMemoryOrderRepository - contains technical details about storing and retrieving data.
   Without interface, we need to directly create instance of low level - InMemoryOrderRepo inside OrderService.
   So if we change repository to JPA - Postgres one - this code need to be changed inside OrderService

   public class OrderService {

        private final InMemoryOrderRepository orderRepository;

        public OrderService(InMemoryOrderRepository orderRepository) {
            this.orderRepository = orderRepository;
        }
    }

    Business logic code - Service code - should not care about where the data is stored. The right repo will be called
    runtime Polymorphism.
* */

public interface OrderRepository {

    void save(SimOrder order);

    Optional<SimOrder> findById(String orderId);

    Optional<SimOrder> findByIdForUpdate(String orderId);
}
