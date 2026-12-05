package com.telecom.sim_order_platform.repository;

import com.telecom.sim_order_platform.entity.SimOrderEntity;
import com.telecom.sim_order_platform.model.SimOrder;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public class PostgresOrderRepository implements OrderRepository{

    private final SimOrderJpaRepository jpaRepository;

    public PostgresOrderRepository (SimOrderJpaRepository jpaRepository) {
        this.jpaRepository =  jpaRepository;
    }


    @Override
    public void save(SimOrder order) {
        /* Save() returns an entity - but again we dont really need it back since the
        Order id is being created in application and not by DB  - so we already know it.
        Hence kept as VOID.
         */

        SimOrderEntity entity = new SimOrderEntity(
                order.orderId(),
                order.customerId(),
                order.simType(),
                order.planCode(),
                order.status()
        );
        jpaRepository.save(entity);
        //JPA internally determines whether to use persist() or merge()
    }

    @Override
    public Optional<SimOrder> findById(String orderId) {
        return jpaRepository.findById(orderId)
                .map(this::toDomain);
    }

    @Override
    public Optional<SimOrder> findByIdForUpdate(String orderId) {
        return jpaRepository.findByOrderIdForUpdate(orderId)
                .map(this::toDomain);
    }


    private SimOrder toDomain(SimOrderEntity entity) {
        return new SimOrder(
                entity.getOrderId(),
                entity.getCustomerId(),
                entity.getSimType(),
                entity.getPlanCode(),
                entity.getStatus()
        );
    }
}
