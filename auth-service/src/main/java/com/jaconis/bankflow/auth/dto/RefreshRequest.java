package com.jaconis.bankflow.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "Refresh token para renovar o JWT")
public record RefreshRequest(
        @NotBlank(message = "refreshToken é obrigatório")
        @Schema(example = "dGhpcy1pcy1hLXJlZnJlc2gtdG9rZW4")
        String refreshToken
) {
}
