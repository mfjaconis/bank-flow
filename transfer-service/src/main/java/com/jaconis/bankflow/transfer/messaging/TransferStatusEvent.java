package com.jaconis.bankflow.transfer.messaging;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record TransferStatusEvent(
        UUID eventId,
        UUID transferId,
        String status,
        String reason,
        BigDecimal amount,
        String currency,
        UUID sourceAccountId,
        UUID destinationAccountId,
        Instant occurredAt
) {}
