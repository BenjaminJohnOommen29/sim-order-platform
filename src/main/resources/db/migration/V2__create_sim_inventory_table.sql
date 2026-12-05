CREATE TABLE sim_inventory (
   sim_type VARCHAR(30) PRIMARY KEY,
   available_quantity INTEGER NOT NULL,

   CONSTRAINT chk_inventory_quantity
        CHECK (available_quantity >=0)
   );
