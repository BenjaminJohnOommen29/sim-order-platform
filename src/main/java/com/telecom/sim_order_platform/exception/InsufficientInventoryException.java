package com.telecom.sim_order_platform.exception;

public class InsufficientInventoryException extends RuntimeException {

    public InsufficientInventoryException(String simType) {
        super("Insufficient inventory for SIM type: " + simType);
    }
}