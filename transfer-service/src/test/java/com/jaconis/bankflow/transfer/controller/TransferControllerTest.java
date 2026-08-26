package com.jaconis.bankflow.transfer.controller;

import com.jaconis.bankflow.transfer.dto.CreateTransferRequest;
import com.jaconis.bankflow.transfer.dto.TransferResponse;
import com.jaconis.bankflow.transfer.entity.TransferStatus;
import com.jaconis.bankflow.transfer.exception.ApiExceptionHandler;
import com.jaconis.bankflow.transfer.exception.IdempotencyConflictException;
import com.jaconis.bankflow.transfer.service.TransferService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = TransferController.class)
@Import(ApiExceptionHandler.class)
@AutoConfigureMockMvc
class TransferControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    TransferService transferService;

    @Test
    void create_withoutIdempotencyKey_returns400() throws Exception {
        mockMvc.perform(post("/transfers")
                        .header(TransferController.USER_ID_HEADER, "22222222-2222-2222-2222-222222222222")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "sourceAccountId": "11111111-1111-1111-1111-111111111111",
                                  "destinationAccountId": "33333333-3333-3333-3333-333333333333",
                                  "amount": 10.00
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Header Idempotency-Key é obrigatório"));
    }

    @Test
    void create_ok_returns201() throws Exception {
        UUID userId = UUID.fromString("22222222-2222-2222-2222-222222222222");
        TransferResponse response = new TransferResponse(
                UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa"),
                UUID.fromString("11111111-1111-1111-1111-111111111111"),
                UUID.fromString("33333333-3333-3333-3333-333333333333"),
                new BigDecimal("10.00"),
                "BRL",
                TransferStatus.PENDING,
                userId,
                Instant.parse("2026-01-01T00:00:00Z"),
                Instant.parse("2026-01-01T00:00:00Z")
        );
        when(transferService.create(eq(userId), eq("idem-1"), any(CreateTransferRequest.class)))
                .thenReturn(response);

        mockMvc.perform(post("/transfers")
                        .header(TransferController.USER_ID_HEADER, userId.toString())
                        .header(TransferController.IDEMPOTENCY_KEY_HEADER, "idem-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "sourceAccountId": "11111111-1111-1111-1111-111111111111",
                                  "destinationAccountId": "33333333-3333-3333-3333-333333333333",
                                  "amount": 10.00
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa"))
                .andExpect(jsonPath("$.status").value("PENDING"));

        verify(transferService).create(eq(userId), eq("idem-1"), any(CreateTransferRequest.class));
    }

    @Test
    void create_idempotencyConflict_returns409() throws Exception {
        UUID userId = UUID.fromString("22222222-2222-2222-2222-222222222222");
        when(transferService.create(eq(userId), eq("idem-1"), any(CreateTransferRequest.class)))
                .thenThrow(new IdempotencyConflictException());

        mockMvc.perform(post("/transfers")
                        .header(TransferController.USER_ID_HEADER, userId.toString())
                        .header(TransferController.IDEMPOTENCY_KEY_HEADER, "idem-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "sourceAccountId": "11111111-1111-1111-1111-111111111111",
                                  "destinationAccountId": "33333333-3333-3333-3333-333333333333",
                                  "amount": 10.00
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void getById_ok_returns200() throws Exception {
        UUID userId = UUID.fromString("22222222-2222-2222-2222-222222222222");
        UUID transferId = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
        TransferResponse response = new TransferResponse(
                transferId,
                UUID.fromString("11111111-1111-1111-1111-111111111111"),
                UUID.fromString("33333333-3333-3333-3333-333333333333"),
                new BigDecimal("10.00"),
                "BRL",
                TransferStatus.PENDING,
                userId,
                Instant.parse("2026-01-01T00:00:00Z"),
                Instant.parse("2026-01-01T00:00:00Z")
        );
        when(transferService.getById(transferId, userId)).thenReturn(response);

        mockMvc.perform(get("/transfers/{id}", transferId)
                        .header(TransferController.USER_ID_HEADER, userId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(transferId.toString()));
    }
}
