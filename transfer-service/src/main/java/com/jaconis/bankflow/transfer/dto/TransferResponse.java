package com.jaconis.bankflow.transfer.dto;

import com.jaconis.bankflow.transfer.entity.TransferStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Schema(description = "Transferência")
public record TransferResponse(
        @Schema(example = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa")
        UUID id,

        UUID sourceAccountId,
        UUID destinationAccountId,

        @Schema(example = "100.00")
        BigDecimal amount,

        @Schema(example = "BRL")
        String currency,

        @Schema(example = "PENDING", allowableValues = {"PENDING", "COMPLETED", "FAILED", "REVERSED"})
        TransferStatus status,

        UUID requestedByUserId,
        Instant createdAt,
        Instant updatedAt
) {}
