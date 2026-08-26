package com.jaconis.bankflow.transfer.client;

import java.util.UUID;

public record AccountView(
        UUID id,
        UUID userId,
        String status,
        String currency
) {
    public boolean isActive() {
        return "ACTIVE".equalsIgnoreCase(status);
    }
}
