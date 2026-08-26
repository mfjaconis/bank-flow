package com.jaconis.bankflow.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.UUID;

@Schema(description = "E-mail do usuário (uso interno entre serviços)")
public record UserEmailResponse(
        @Schema(example = "22222222-2222-2222-2222-222222222222")
        UUID id,
        @Schema(example = "user@example.com")
        String email
) {
}
