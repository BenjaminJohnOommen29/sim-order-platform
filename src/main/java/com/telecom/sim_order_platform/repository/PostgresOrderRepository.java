package com.telecom.sim_order_platform.repository;

import com.telecom.sim_order_platform.model.SimOrder;

import java.util.Optional;

public class PostgresOrderRepository implements OrderRepository{

    private final SimOrderJpaRepository jpaRepository;

    public PostgresOrderRepository (SimOrderJpaRepository jpaRepository) {
        this.jpaRepository =  jpaRepository;
    }


    @Override
    public void save(SimOrder order) {
        throw new UnsupportedOperationException("Not implemented yet");
    }

    @Override
    public Optional<SimOrder> findById(String orderId) {
        throw new UnsupportedOperationException("Not implemented yet");
    }
}
