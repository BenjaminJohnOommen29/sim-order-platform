package com.telecom.sim_order_platform.repository;

import com.telecom.sim_order_platform.entity.InventoryReservationEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;


/* extends: used when an Interface inherit another interface.
   implements: when a class inherit an interface.
   extends: when a class inherit another class.
 */

public interface InventoryReservationJpaRepository extends JpaRepository<InventoryReservationEntity, String> {
    Optional<InventoryReservationEntity> findByOrderId(String orderId);
}
