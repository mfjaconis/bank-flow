package com.jaconis.bankflow.transfer.entity;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TransferTest {

    @Test
    void newTransfer_startsAsPending() {
        UUID userId = UUID.randomUUID();
        Transfer transfer = new Transfer(
                UUID.randomUUID(),
                UUID.randomUUID(),
                new BigDecimal("25.50"),
                "BRL",
                userId
        );

        assertEquals(TransferStatus.PENDING, transfer.getStatus());
        assertTrue(transfer.isRequestedBy(userId));
    }

    @Test
    void markCompleted_updatesStatus() {
        Transfer transfer = new Transfer(
                UUID.randomUUID(),
                UUID.randomUUID(),
                BigDecimal.TEN,
                "BRL",
                UUID.randomUUID()
        );

        transfer.markCompleted();
        assertEquals(TransferStatus.COMPLETED, transfer.getStatus());
    }
}
