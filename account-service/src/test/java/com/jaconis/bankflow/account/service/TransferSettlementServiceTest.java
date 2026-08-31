package com.jaconis.bankflow.account.service;

import com.jaconis.bankflow.account.entity.Account;
import com.jaconis.bankflow.account.entity.ProcessedEvent;
import com.jaconis.bankflow.account.messaging.BankingMessaging;
import com.jaconis.bankflow.account.messaging.TransferRequestedEvent;
import com.jaconis.bankflow.account.messaging.TransferStatusEvent;
import com.jaconis.bankflow.account.repository.AccountRepository;
import com.jaconis.bankflow.account.repository.ProcessedEventRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TransferSettlementServiceTest {

    @Mock
    AccountRepository accountRepository;
    @Mock
    ProcessedEventRepository processedEventRepository;
    @Mock
    LedgerService ledgerService;
    @Mock
    RabbitTemplate rabbitTemplate;
    @InjectMocks
    TransferSettlementService settlementService;

    @Test
    void settle_ok_recordsLedgerAndPublishesCompleted() {
        UUID eventId = UUID.randomUUID();
        UUID transferId = UUID.randomUUID();
        UUID sourceId = UUID.randomUUID();
        UUID destId = UUID.randomUUID();

        Account source = new Account(UUID.randomUUID(), "BRL");
        ReflectionTestUtils.setField(source, "id", sourceId);
        source.credit(new BigDecimal("200.00"));
        Account dest = new Account(UUID.randomUUID(), "BRL");
        ReflectionTestUtils.setField(dest, "id", destId);

        when(processedEventRepository.existsById(eventId)).thenReturn(false);
        when(accountRepository.findByIdForUpdate(sourceId)).thenReturn(Optional.of(source));
        when(accountRepository.findByIdForUpdate(destId)).thenReturn(Optional.of(dest));

        TransferRequestedEvent event = new TransferRequestedEvent(
                eventId,
                transferId,
                sourceId,
                destId,
                new BigDecimal("50.00"),
                "BRL",
                UUID.randomUUID(),
                Instant.now()
        );

        settlementService.settle(event);

        verify(ledgerService).recordTransfer(source, dest, event.amount(), transferId, eventId);
        verify(accountRepository).save(source);
        verify(accountRepository).save(dest);
        verify(processedEventRepository).save(any(ProcessedEvent.class));

        ArgumentCaptor<TransferStatusEvent> statusCaptor = ArgumentCaptor.forClass(TransferStatusEvent.class);
        verify(rabbitTemplate).convertAndSend(
                eq(BankingMessaging.EXCHANGE),
                eq(BankingMessaging.RK_TRANSFER_COMPLETED),
                statusCaptor.capture()
        );
        assertEquals("COMPLETED", statusCaptor.getValue().status());
    }

    @Test
    void settle_whenInsufficientFunds_publishesRejected() {
        UUID eventId = UUID.randomUUID();
        UUID sourceId = UUID.randomUUID();
        UUID destId = UUID.randomUUID();

        Account source = new Account(UUID.randomUUID(), "BRL");
        ReflectionTestUtils.setField(source, "id", sourceId);
        source.credit(new BigDecimal("10.00"));
        Account dest = new Account(UUID.randomUUID(), "BRL");
        ReflectionTestUtils.setField(dest, "id", destId);

        when(processedEventRepository.existsById(eventId)).thenReturn(false);
        when(accountRepository.findByIdForUpdate(sourceId)).thenReturn(Optional.of(source));
        when(accountRepository.findByIdForUpdate(destId)).thenReturn(Optional.of(dest));

        TransferRequestedEvent event = new TransferRequestedEvent(
                eventId,
                UUID.randomUUID(),
                sourceId,
                destId,
                new BigDecimal("50.00"),
                "BRL",
                UUID.randomUUID(),
                Instant.now()
        );

        settlementService.settle(event);

        verify(ledgerService, never()).recordTransfer(any(), any(), any(), any(), any());
        verify(rabbitTemplate).convertAndSend(
                eq(BankingMessaging.EXCHANGE),
                eq(BankingMessaging.RK_TRANSFER_REJECTED),
                any(TransferStatusEvent.class)
        );
    }

    @Test
    void settle_whenAlreadyProcessed_skips() {
        UUID eventId = UUID.randomUUID();
        when(processedEventRepository.existsById(eventId)).thenReturn(true);

        TransferRequestedEvent event = new TransferRequestedEvent(
                eventId,
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                new BigDecimal("50.00"),
                "BRL",
                UUID.randomUUID(),
                Instant.now()
        );

        settlementService.settle(event);

        verify(accountRepository, never()).findByIdForUpdate(any());
        verify(ledgerService, never()).recordTransfer(any(), any(), any(), any(), any());
        verify(rabbitTemplate, never()).convertAndSend(any(), any(), any(Object.class));
    }
}
