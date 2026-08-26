package com.jaconis.bankflow.transfer.client;

public record AccountExistsView(
        boolean exists,
        String status
) {
    public boolean isActive() {
        return exists && "ACTIVE".equalsIgnoreCase(status);
    }
}
