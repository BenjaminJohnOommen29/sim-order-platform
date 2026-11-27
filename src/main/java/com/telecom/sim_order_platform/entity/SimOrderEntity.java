package com.telecom.sim_order_platform.entity;


import com.telecom.sim_order_platform.model.OrderStatus;
import jakarta.persistence.*;

@Entity
@Table(name = "sim_orders")
public class SimOrderEntity {

    public String getOrderId() {
        return orderId;
    }

    public String getCustomerId() {
        return customerId;
    }

    public String getSimType() {
        return simType;
    }

    public String getPlanCode() {
        return planCode;
    }

    public OrderStatus getStatus() {
        return status;
    }

    @Id
    @Column(name = "order_id", length = 36)
    private String orderId;

    @Column(name = "customer_id", nullable = false, length = 100)
    private String customerId;

    @Column(name = "sim_type", nullable = false, length = 30)
    private String simType;

    @Column(name = "plan_code", nullable = false, length = 50)
    private String planCode;

    @Enumerated(EnumType.STRING)//String stores enum constant name in DB table - whereas ORDINAL Enum type stores numerical position.
    @Column(name = "status", nullable = false, length = 30)
    private OrderStatus status;

    protected SimOrderEntity(){
  /*
    JPA requires an entity to have a public or protected no-argument constructor. When Hibernate retrieves a database row,
    it needs a mechanism to instantiate the entity and populate its persistent fields. I've deliberately chosen protected rather than public
    because application code should not normally create an empty order entity. (for protection - of who can invoke the constructor
     */
    }
    public SimOrderEntity( //For Application code constructing a populated entity
            String orderId,
            String customerId,
            String simType,
            String planCode,
            OrderStatus status
    ) {
        this.orderId = orderId;
        this.customerId = customerId;
        this.simType = simType;
        this.planCode = planCode;
        this.status = status;
    }



}
