package com.jaconis.bankflow.account.dto;

import com.jaconis.bankflow.account.entity.AccountStatus;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Existência e status da conta")
public record AccountExistsResponse(
        @Schema(example = "true")
        boolean exists,

        @Schema(example = "ACTIVE", nullable = true)
        AccountStatus status
) {}
