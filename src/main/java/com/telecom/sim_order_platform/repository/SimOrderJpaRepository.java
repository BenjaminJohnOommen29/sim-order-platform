package com.telecom.sim_order_platform.repository;

import com.telecom.sim_order_platform.entity.SimOrderEntity;
import org.springframework.data.jpa.repository.JpaRepository;


/* extends: used when an Interface inherit another interface.
   implements: when a class inherit an interface.
   extends: when a class inherit another class.
 */

public interface SimOrderJpaRepository extends JpaRepository<SimOrderEntity, String> {
}
