package com.jaconis.bankflow.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Resposta do logout global")
public record LogoutResponse(
        @Schema(example = "Logout realizado com sucesso")
        String message,

        @Schema(description = "Quantidade de refresh tokens revogados", example = "3")
        int revokedTokens
) {
}
