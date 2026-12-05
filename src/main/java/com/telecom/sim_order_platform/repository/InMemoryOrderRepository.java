package com.telecom.sim_order_platform.repository;

import com.telecom.sim_order_platform.model.SimOrder;
import org.springframework.stereotype.Repository;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

//@Repository
public class InMemoryOrderRepository implements OrderRepository{

    private final Map<String, SimOrder> orders = new ConcurrentHashMap<>(); //Normal hashmap is not thread safe - Concurrent calls from two customers might fail


    @Override
    public void save(SimOrder order){
        orders.put(order.orderId(),order);
    }

    @Override //to override the method declared in a parent class or interface.
    public Optional<SimOrder> findById(String orderId){ //Optional just explicitly communicates - this method might return an order or null.
        return Optional.ofNullable(orders.get(orderId));
    }

    @Override
    public Optional<SimOrder> findByIdForUpdate(String orderId) {
        // Supports sequential tests only; does not provide transaction-scoped locking.
        return findById(orderId);
    }

}
