package com.jaconis.bankflow.transfer.messaging;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record TransferRequestedEvent(
        UUID eventId,
        UUID transferId,
        UUID sourceAccountId,
        UUID destinationAccountId,
        BigDecimal amount,
        String currency,
        UUID requestedByUserId,
        Instant occurredAt
) {}
