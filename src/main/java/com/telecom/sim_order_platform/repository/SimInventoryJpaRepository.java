package com.telecom.sim_order_platform.repository;

import com.telecom.sim_order_platform.entity.SimInventoryEntity;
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

public interface SimInventoryJpaRepository extends JpaRepository<SimInventoryEntity, String> {


    @Lock(LockModeType.PESSIMISTIC_WRITE) //Read with a lock before modification
    @Query("SELECT i FROM SimInventoryEntity i WHERE i.simType = :simType")
    Optional<SimInventoryEntity> findBySimTypeForUpdate(
            @Param("simType") String simType);


}
