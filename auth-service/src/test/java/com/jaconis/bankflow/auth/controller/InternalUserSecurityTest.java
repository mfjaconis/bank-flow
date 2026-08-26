package com.jaconis.bankflow.auth.controller;

import com.jaconis.bankflow.auth.config.SecurityConfig;
import com.jaconis.bankflow.auth.dto.UserEmailResponse;
import com.jaconis.bankflow.auth.exception.ApiExceptionHandler;
import com.jaconis.bankflow.auth.security.InternalApiKeyFilter;
import com.jaconis.bankflow.auth.security.JwtAuthenticationEntryPoint;
import com.jaconis.bankflow.auth.security.JwtAuthenticationFilter;
import com.jaconis.bankflow.auth.security.JwtService;
import com.jaconis.bankflow.auth.service.AuthService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = InternalUserController.class)
@Import({
        ApiExceptionHandler.class,
        SecurityConfig.class,
        JwtAuthenticationFilter.class,
        JwtAuthenticationEntryPoint.class,
        InternalApiKeyFilter.class
})
@TestPropertySource(properties = "app.internal.api-key=test-internal-key")
@AutoConfigureMockMvc
class InternalUserSecurityTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    AuthService authService;

    @MockitoBean
    JwtService jwtService;

    @Test
    void email_withoutApiKey_returns401() throws Exception {
        mockMvc.perform(get("/internal/users/{id}/email", UUID.randomUUID()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("API key interna inválida ou ausente"));
    }

    @Test
    void email_withWrongApiKey_returns401() throws Exception {
        mockMvc.perform(get("/internal/users/{id}/email", UUID.randomUUID())
                        .header(InternalApiKeyFilter.HEADER, "wrong-key"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void email_withValidApiKey_returns200() throws Exception {
        UUID userId = UUID.fromString("11111111-1111-1111-1111-111111111111");
        when(authService.emailById(userId)).thenReturn(new UserEmailResponse(userId, "a@b.com"));

        mockMvc.perform(get("/internal/users/{id}/email", userId)
                        .header(InternalApiKeyFilter.HEADER, "test-internal-key"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("a@b.com"));
    }
}
