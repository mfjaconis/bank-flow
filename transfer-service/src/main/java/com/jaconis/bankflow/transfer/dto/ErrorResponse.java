package com.jaconis.bankflow.transfer.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

@Schema(description = "Erro padrão da API")
public record ErrorResponse(
        Instant timestamp,

        @Schema(example = "409")
        int status,

        @Schema(example = "Idempotency-Key já usada com corpo diferente")
        String message,

        @Schema(example = "/transfers")
        String path
) {}
