package com.telecom.sim_order_platform.repository;

import com.telecom.sim_order_platform.entity.SimOrderEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;


/* extends: used when an Interface inherit another interface.
   implements: when a class inherit an interface.
   extends: when a class inherit another class.
 */

public interface SimOrderJpaRepository extends JpaRepository<SimOrderEntity, String> {

    /* LockModeType.PESSIMISTIC_WRITE - The type of protection we want, not the type of SQL we are executing.
    Intention = I want to read this data because I intend to modify it - Anneram Just Select query can still read it.

    LockModeType.PESSIMISTIC_READ -
    Intention = I want to read this data and prevent others from modifying it until my transaction finishes.
     */

    // PESSIMISTIC_READ: Allows concurrent shared reads but blocks conflicting writes until the transaction completes.
    // PESSIMISTIC_WRITE: Acquires a lock while reading to prevent competing transactions from locking or modifying the row for an update.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
   @Query("SELECT o FROM SimOrderEntity o WHERE o.orderId = :orderId")
    Optional<SimOrderEntity> findByOrderIdForUpdate(@Param("orderId") String orderId);
}
