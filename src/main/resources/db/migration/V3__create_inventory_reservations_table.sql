CREATE TABLE inventory_reservations (
    reservation_id VARCHAR(36) PRIMARY KEY,
    order_id VARCHAR(36) NOT NULL,
    sim_type VARCHAR(30) NOT NULL,
    quantity INTEGER NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uq_reservation_order
        UNIQUE (order_id),

    CONSTRAINT fk_reservation_order
        FOREIGN KEY (order_id)
        REFERENCES sim_orders (order_id),

    CONSTRAINT fk_reservation_inventory
        FOREIGN KEY (sim_type)
        REFERENCES sim_inventory (sim_type),

    CONSTRAINT chk_reservation_quantity
        CHECK (quantity > 0)

);