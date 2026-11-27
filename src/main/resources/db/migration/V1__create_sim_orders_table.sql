CREATE TABLE sim_orders(
    order_id VARCHAR(36) PRIMARY KEY,
    customer_id VARCHAR(100) NOT NULL,
    sim_type VARCHAR(30) NOT NULL,
    plan_code VARCHAR(50) NOT NULL,
    status VARCHAR(30) NOT NULL
);



