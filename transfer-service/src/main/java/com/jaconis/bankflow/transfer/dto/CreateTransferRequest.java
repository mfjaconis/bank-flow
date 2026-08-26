package com.jaconis.bankflow.transfer.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.UUID;

@Schema(description = "Solicitação de transferência entre contas")
public record CreateTransferRequest(
        @NotNull(message = "Conta de origem é obrigatória")
        @Schema(example = "11111111-1111-1111-1111-111111111111")
        UUID sourceAccountId,

        @NotNull(message = "Conta de destino é obrigatória")
        @Schema(example = "22222222-2222-2222-2222-222222222222")
        UUID destinationAccountId,

        @NotNull(message = "Valor é obrigatório")
        @DecimalMin(value = "0.01", message = "Valor deve ser maior que zero")
        @Digits(integer = 17, fraction = 2, message = "Valor deve ter no máximo 2 casas decimais")
        @Schema(example = "100.00")
        BigDecimal amount
) {}
