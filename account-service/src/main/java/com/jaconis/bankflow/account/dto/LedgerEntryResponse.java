package com.jaconis.bankflow.account.dto;

import com.jaconis.bankflow.account.entity.LedgerEntryType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record LedgerEntryResponse(
        UUID id,
        UUID transferId,
        UUID eventId,
        LedgerEntryType entryType,
        BigDecimal amount,
        BigDecimal balanceAfter,
        String currency,
        String description,
        Instant createdAt
) {
}
