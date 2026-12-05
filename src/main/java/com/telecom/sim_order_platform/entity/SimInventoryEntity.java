package com.telecom.sim_order_platform.entity;

import com.telecom.sim_order_platform.exception.InsufficientInventoryException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "sim_inventory")
public class SimInventoryEntity {

    @Id
    @Column(name = "sim_type", length = 30)
    private String simType;

    @Column(name = "available_quantity", nullable = false)
    private int availableQuantity;

    protected SimInventoryEntity() {
         /*
    JPA requires an entity to have a public or protected no-argument constructor. When Hibernate retrieves a database row,
    it needs a mechanism to instantiate the entity and populate its persistent fields. I've deliberately chosen protected rather than public
    because application code should not normally create an empty order entity. (for protection - of who can invoke the constructor
     */
    }

    public SimInventoryEntity(String simType, int availableQuantity) {
        this.simType = simType;
        this.availableQuantity = availableQuantity;
    }

    public String getSimType() {
        return simType;
    }

    public int getAvailableQuantity() {
        return availableQuantity;
    }

    public void reserveOne() {
        // Validate availability - Reduce available quantity
        if (availableQuantity <= 0) {
            throw new InsufficientInventoryException(simType);
        }
        availableQuantity--;
    }
}