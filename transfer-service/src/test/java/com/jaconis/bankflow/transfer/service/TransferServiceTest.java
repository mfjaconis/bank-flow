package com.jaconis.bankflow.transfer.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jaconis.bankflow.transfer.client.AccountClient;
import com.jaconis.bankflow.transfer.client.AccountExistsView;
import com.jaconis.bankflow.transfer.client.AccountView;
import com.jaconis.bankflow.transfer.dto.CreateTransferRequest;
import com.jaconis.bankflow.transfer.dto.TransferResponse;
import com.jaconis.bankflow.transfer.entity.IdempotencyKeyEntity;
import com.jaconis.bankflow.transfer.entity.Transfer;
import com.jaconis.bankflow.transfer.entity.TransferStatus;
import com.jaconis.bankflow.transfer.exception.AccountNotActiveException;
import com.jaconis.bankflow.transfer.exception.AccountNotFoundException;
import com.jaconis.bankflow.transfer.exception.IdempotencyConflictException;
import com.jaconis.bankflow.transfer.exception.SameAccountTransferException;
import com.jaconis.bankflow.transfer.exception.TransferAccessDeniedException;
import com.jaconis.bankflow.transfer.exception.TransferNotFoundException;
import com.jaconis.bankflow.transfer.messaging.TransferEventPublisher;
import com.jaconis.bankflow.transfer.messaging.TransferRequestedEvent;
import com.jaconis.bankflow.transfer.repository.IdempotencyKeyRepository;
import com.jaconis.bankflow.transfer.repository.TransferRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TransferServiceTest {

    private static final UUID USER_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final UUID SOURCE = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID DEST = UUID.fromString("33333333-3333-3333-3333-333333333333");

    @Mock
    TransferRepository transferRepository;

    @Mock
    IdempotencyKeyRepository idempotencyKeyRepository;

    @Mock
    AccountClient accountClient;

    @Mock
    TransferEventPublisher transferEventPublisher;

    @Mock
    TransferAuditService transferAuditService;

    TransferService transferService;

    @BeforeEach
    void setUp() {
        transferService = new TransferService(
                transferRepository,
                idempotencyKeyRepository,
                accountClient,
                new ObjectMapper().findAndRegisterModules(),
                transferEventPublisher,
                transferAuditService
        );
    }

    @Test
    void create_ok_persistsPendingTransferPublishesEvent() {
        when(idempotencyKeyRepository.findById("key-1")).thenReturn(Optional.empty());
        when(accountClient.getOwnedAccount(SOURCE, USER_ID))
                .thenReturn(new AccountView(SOURCE, USER_ID, "ACTIVE", "BRL"));
        when(accountClient.getAccountExists(DEST))
                .thenReturn(new AccountExistsView(true, "ACTIVE"));
        when(transferRepository.save(any(Transfer.class))).thenAnswer(invocation -> {
            Transfer transfer = invocation.getArgument(0);
            ReflectionTestUtils.setField(transfer, "id",
                    UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa"));
            return transfer;
        });

        CreateTransferRequest request = new CreateTransferRequest(SOURCE, DEST, new BigDecimal("100.00"));
        TransferResponse response = transferService.create(USER_ID, "key-1", request);

        assertEquals(TransferStatus.PENDING, response.status());
        assertEquals(new BigDecimal("100.00"), response.amount());
        assertEquals("BRL", response.currency());
        assertEquals(USER_ID, response.requestedByUserId());

        ArgumentCaptor<IdempotencyKeyEntity> keyCaptor = ArgumentCaptor.forClass(IdempotencyKeyEntity.class);
        verify(idempotencyKeyRepository).save(keyCaptor.capture());
        assertEquals("key-1", keyCaptor.getValue().getIdempotencyKey());
        assertEquals(201, keyCaptor.getValue().getHttpStatus());

        ArgumentCaptor<TransferRequestedEvent> eventCaptor = ArgumentCaptor.forClass(TransferRequestedEvent.class);
        verify(transferEventPublisher).publishRequestedAfterCommit(eventCaptor.capture());
        assertEquals(response.id(), eventCaptor.getValue().transferId());
        assertEquals(SOURCE, eventCaptor.getValue().sourceAccountId());
        assertEquals(DEST, eventCaptor.getValue().destinationAccountId());
        verify(transferAuditService).logCreated(any(Transfer.class), any(UUID.class));
    }

    @Test
    void create_sameKeySameBody_returnsStoredResponseWithoutNewTransfer() throws Exception {
        CreateTransferRequest request = new CreateTransferRequest(SOURCE, DEST, new BigDecimal("50.00"));
        TransferResponse stored = new TransferResponse(
                UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa"),
                SOURCE,
                DEST,
                new BigDecimal("50.00"),
                "BRL",
                TransferStatus.PENDING,
                USER_ID,
                java.time.Instant.parse("2026-01-01T00:00:00Z"),
                java.time.Instant.parse("2026-01-01T00:00:00Z")
        );
        ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();
        String bodyHash = hash(SOURCE, DEST, "50.00");
        IdempotencyKeyEntity entity = new IdempotencyKeyEntity(
                "key-1",
                bodyHash,
                mapper.writeValueAsString(stored),
                201
        );
        when(idempotencyKeyRepository.findById("key-1")).thenReturn(Optional.of(entity));

        TransferResponse response = transferService.create(USER_ID, "key-1", request);

        assertEquals(stored.id(), response.id());
        assertEquals(stored.amount(), response.amount());
        verify(transferRepository, never()).save(any());
        verify(accountClient, never()).getOwnedAccount(any(), any());
        verify(transferEventPublisher, never()).publishRequestedAfterCommit(any());
        verify(transferAuditService, never()).logCreated(any(), any());
    }

    @Test
    void create_sameKeyDifferentBody_throwsConflict() {
        String bodyHash = hash(SOURCE, DEST, "50.00");
        IdempotencyKeyEntity entity = new IdempotencyKeyEntity("key-1", bodyHash, "{}", 201);
        when(idempotencyKeyRepository.findById("key-1")).thenReturn(Optional.of(entity));

        CreateTransferRequest different = new CreateTransferRequest(SOURCE, DEST, new BigDecimal("99.00"));

        assertThrows(IdempotencyConflictException.class,
                () -> transferService.create(USER_ID, "key-1", different));
        verify(transferRepository, never()).save(any());
    }

    @Test
    void create_sameSourceAndDestination_throwsBadRequest() {
        when(idempotencyKeyRepository.findById("key-1")).thenReturn(Optional.empty());
        CreateTransferRequest request = new CreateTransferRequest(SOURCE, SOURCE, new BigDecimal("10.00"));

        assertThrows(SameAccountTransferException.class,
                () -> transferService.create(USER_ID, "key-1", request));
        verify(transferRepository, never()).save(any());
    }

    @Test
    void create_whenDestinationMissing_throwsNotFound() {
        when(idempotencyKeyRepository.findById("key-1")).thenReturn(Optional.empty());
        when(accountClient.getOwnedAccount(SOURCE, USER_ID))
                .thenReturn(new AccountView(SOURCE, USER_ID, "ACTIVE", "BRL"));
        when(accountClient.getAccountExists(DEST))
                .thenReturn(new AccountExistsView(false, null));

        CreateTransferRequest request = new CreateTransferRequest(SOURCE, DEST, new BigDecimal("10.00"));

        assertThrows(AccountNotFoundException.class,
                () -> transferService.create(USER_ID, "key-1", request));
        verify(transferRepository, never()).save(any());
    }

    @Test
    void create_whenSourceBlocked_throwsNotActive() {
        when(idempotencyKeyRepository.findById("key-1")).thenReturn(Optional.empty());
        when(accountClient.getOwnedAccount(SOURCE, USER_ID))
                .thenReturn(new AccountView(SOURCE, USER_ID, "BLOCKED", "BRL"));

        CreateTransferRequest request = new CreateTransferRequest(SOURCE, DEST, new BigDecimal("10.00"));

        assertThrows(AccountNotActiveException.class,
                () -> transferService.create(USER_ID, "key-1", request));
        verify(transferRepository, never()).save(any());
    }

    @Test
    void getById_whenOtherUser_throwsForbidden() {
        UUID transferId = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
        Transfer transfer = new Transfer(SOURCE, DEST, new BigDecimal("10.00"), "BRL", USER_ID);
        ReflectionTestUtils.setField(transfer, "id", transferId);
        when(transferRepository.findById(transferId)).thenReturn(Optional.of(transfer));

        UUID other = UUID.fromString("99999999-9999-9999-9999-999999999999");
        assertThrows(TransferAccessDeniedException.class,
                () -> transferService.getById(transferId, other));
    }

    @Test
    void getById_whenMissing_throwsNotFound() {
        UUID transferId = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
        when(transferRepository.findById(transferId)).thenReturn(Optional.empty());

        assertThrows(TransferNotFoundException.class,
                () -> transferService.getById(transferId, USER_ID));
    }

    private static String hash(UUID source, UUID dest, String amount) {
        try {
            var digest = java.security.MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest((source + "|" + dest + "|" + amount)
                    .getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(bytes);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
