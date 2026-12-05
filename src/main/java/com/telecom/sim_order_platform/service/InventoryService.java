package com.telecom.sim_order_platform.service;

import com.telecom.sim_order_platform.entity.InventoryReservationEntity;
import com.telecom.sim_order_platform.entity.SimInventoryEntity;
import com.telecom.sim_order_platform.exception.InsufficientInventoryException;
import com.telecom.sim_order_platform.repository.InventoryReservationJpaRepository;
import com.telecom.sim_order_platform.repository.SimInventoryJpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.UUID;

@Service
public class InventoryService {
    private final SimInventoryJpaRepository inventoryJpaRepository; //Retrieve and update available stock
    private final InventoryReservationJpaRepository reservationJpaRepository; //Retrieve and create reservation records

    public InventoryService(SimInventoryJpaRepository inventoryJpaRepository, InventoryReservationJpaRepository reservationJpaRepository) {
        this.inventoryJpaRepository = inventoryJpaRepository;
        this.reservationJpaRepository = reservationJpaRepository;
    }

    @Transactional
    public void reserveInventory(String orderId, String simType) {

        SimInventoryEntity inventory = inventoryJpaRepository
                .findBySimTypeForUpdate(simType) //Read with lock for update
                .orElseThrow(() -> new InsufficientInventoryException(simType));

        inventory.reserveOne(); //Reduce the count from SimInventory table

        InventoryReservationEntity reservation =
                new InventoryReservationEntity(
                        UUID.randomUUID().toString(),
                        orderId,
                        simType,
                        1,
                        Instant.now()
                );

        reservationJpaRepository.save(reservation);
    }
}
