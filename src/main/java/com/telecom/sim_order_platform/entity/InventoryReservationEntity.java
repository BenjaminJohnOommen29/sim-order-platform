package com.telecom.sim_order_platform.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "inventory_reservations")
public class InventoryReservationEntity {

    @Id
    @Column(name = "reservation_id", length = 36)
    private String reservationId;

    //Foreign key to Sim Order Table/Entity
    @Column(name = "order_id", nullable = false, unique = true, length = 36)
    private String orderId;

    @Column(name = "sim_type", nullable = false, length = 30)
    private String simType;

    @Column(name = "quantity", nullable = false)
    private int quantity;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected InventoryReservationEntity() {
    }

    public InventoryReservationEntity(
            String reservationId,
            String orderId,
            String simType,
            int quantity,
            Instant createdAt) {
        this.reservationId = reservationId;
        this.orderId = orderId;
        this.simType = simType;
        this.quantity = quantity;
        this.createdAt = createdAt;
    }

    public String getReservationId() {
        return reservationId;
    }

    public String getOrderId() {
        return orderId;
    }

    public String getSimType() {
        return simType;
    }

    public int getQuantity() {
        return quantity;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}