package com.jaconis.bankflow.auth.controller;

import com.jaconis.bankflow.auth.dto.ErrorResponse;
import com.jaconis.bankflow.auth.dto.UserEmailResponse;
import com.jaconis.bankflow.auth.service.AuthService;
import io.swagger.v3.oas.annotations.Hidden;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Endpoints internos (rede privada). Não roteados pelo api-gateway.
 */
@RestController
@RequestMapping("/internal/users")
@Hidden
public class InternalUserController {

    private final AuthService authService;

    public InternalUserController(AuthService authService) {
        this.authService = authService;
    }

    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK",
                    content = @Content(schema = @Schema(implementation = UserEmailResponse.class))),
            @ApiResponse(responseCode = "404", description = "Usuário não encontrado",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @GetMapping("/{id}/email")
    public UserEmailResponse emailById(@PathVariable UUID id) {
        return authService.emailById(id);
    }
}
