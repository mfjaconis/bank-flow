package com.jaconis.bankflow.transfer.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jaconis.bankflow.transfer.client.AccountClient;
import com.jaconis.bankflow.transfer.client.AccountExistsView;
import com.jaconis.bankflow.transfer.client.AccountView;
import com.jaconis.bankflow.transfer.dto.CreateTransferRequest;
import com.jaconis.bankflow.transfer.dto.TransferResponse;
import com.jaconis.bankflow.transfer.entity.IdempotencyKeyEntity;
import com.jaconis.bankflow.transfer.entity.Transfer;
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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;

@Service
public class TransferService {

    private static final Logger log = LoggerFactory.getLogger(TransferService.class);
    private static final String DEFAULT_CURRENCY = "BRL";

    private final TransferRepository transferRepository;
    private final IdempotencyKeyRepository idempotencyKeyRepository;
    private final AccountClient accountClient;
    private final ObjectMapper objectMapper;
    private final TransferEventPublisher transferEventPublisher;
    private final TransferAuditService transferAuditService;

    public TransferService(
            TransferRepository transferRepository,
            IdempotencyKeyRepository idempotencyKeyRepository,
            AccountClient accountClient,
            ObjectMapper objectMapper,
            TransferEventPublisher transferEventPublisher,
            TransferAuditService transferAuditService
    ) {
        this.transferRepository = transferRepository;
        this.idempotencyKeyRepository = idempotencyKeyRepository;
        this.accountClient = accountClient;
        this.objectMapper = objectMapper;
        this.transferEventPublisher = transferEventPublisher;
        this.transferAuditService = transferAuditService;
    }

    @Transactional
    public TransferResponse create(UUID userId, String idempotencyKey, CreateTransferRequest request) {
        String bodyHash = hashBody(request);

        Optional<IdempotencyKeyEntity> existing = idempotencyKeyRepository.findById(idempotencyKey);
        if (existing.isPresent()) {
            log.info("Idempotent replay for key={}", idempotencyKey);
            return replayOrConflict(existing.get(), bodyHash);
        }

        validateAccounts(userId, request);

        Transfer transfer = new Transfer(
                request.sourceAccountId(),
                request.destinationAccountId(),
                request.amount(),
                DEFAULT_CURRENCY,
                userId
        );
        Transfer saved = transferRepository.save(transfer);
        TransferResponse response = toResponse(saved);

        idempotencyKeyRepository.save(new IdempotencyKeyEntity(
                idempotencyKey,
                bodyHash,
                serialize(response),
                HttpStatus.CREATED.value()
        ));

        UUID eventId = UUID.randomUUID();
        MDC.put("transferId", saved.getId().toString());
        MDC.put("eventId", eventId.toString());
        try {
            log.info(
                    "Transfer created PENDING transferId={} amount={} source={} destination={}",
                    saved.getId(),
                    saved.getAmount(),
                    saved.getSourceAccountId(),
                    saved.getDestinationAccountId()
            );

            transferEventPublisher.publishRequestedAfterCommit(new TransferRequestedEvent(
                    eventId,
                    saved.getId(),
                    saved.getSourceAccountId(),
                    saved.getDestinationAccountId(),
                    saved.getAmount(),
                    saved.getCurrency(),
                    saved.getRequestedByUserId(),
                    Instant.now()
            ));
            transferAuditService.logCreated(saved, eventId);
        } finally {
            MDC.remove("transferId");
            MDC.remove("eventId");
        }

        return response;
    }

    @Transactional(readOnly = true)
    public TransferResponse getById(UUID transferId, UUID requesterId) {
        Transfer transfer = transferRepository.findById(transferId)
                .orElseThrow(TransferNotFoundException::new);

        if (!transfer.isRequestedBy(requesterId)) {
            throw new TransferAccessDeniedException();
        }

        return toResponse(transfer);
    }

    private void validateAccounts(UUID userId, CreateTransferRequest request) {
        if (request.sourceAccountId().equals(request.destinationAccountId())) {
            throw new SameAccountTransferException();
        }

        AccountView source = accountClient.getOwnedAccount(request.sourceAccountId(), userId);
        if (!source.isActive()) {
            throw new AccountNotActiveException();
        }

        AccountExistsView destination = accountClient.getAccountExists(request.destinationAccountId());
        if (!destination.exists()) {
            throw new AccountNotFoundException();
        }
        if (!destination.isActive()) {
            throw new AccountNotActiveException();
        }
    }

    private TransferResponse replayOrConflict(IdempotencyKeyEntity existing, String bodyHash) {
        if (!existing.getBodyHash().equals(bodyHash)) {
            throw new IdempotencyConflictException();
        }
        return deserialize(existing.getResponseBody());
    }

    private String hashBody(CreateTransferRequest request) {
        String canonical = request.sourceAccountId()
                + "|"
                + request.destinationAccountId()
                + "|"
                + request.amount().toPlainString();
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(canonical.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 não disponível", e);
        }
    }

    private String serialize(TransferResponse response) {
        try {
            return objectMapper.writeValueAsString(response);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Falha ao serializar resposta de idempotência", e);
        }
    }

    private TransferResponse deserialize(String json) {
        try {
            return objectMapper.readValue(json, TransferResponse.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Falha ao desserializar resposta de idempotência", e);
        }
    }

    private static TransferResponse toResponse(Transfer transfer) {
        return new TransferResponse(
                transfer.getId(),
                transfer.getSourceAccountId(),
                transfer.getDestinationAccountId(),
                transfer.getAmount(),
                transfer.getCurrency(),
                transfer.getStatus(),
                transfer.getRequestedByUserId(),
                transfer.getCreatedAt(),
                transfer.getUpdatedAt()
        );
    }
}
