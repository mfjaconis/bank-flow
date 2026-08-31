package com.jaconis.bankflow.account.service;

import com.jaconis.bankflow.account.entity.Account;
import com.jaconis.bankflow.account.entity.AccountStatus;
import com.jaconis.bankflow.account.entity.ProcessedEvent;
import com.jaconis.bankflow.account.messaging.BankingMessaging;
import com.jaconis.bankflow.account.messaging.TransferRequestedEvent;
import com.jaconis.bankflow.account.messaging.TransferStatusEvent;
import com.jaconis.bankflow.account.repository.AccountRepository;
import com.jaconis.bankflow.account.repository.ProcessedEventRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
public class TransferSettlementService {

    private static final Logger log = LoggerFactory.getLogger(TransferSettlementService.class);

    private final AccountRepository accountRepository;
    private final ProcessedEventRepository processedEventRepository;
    private final LedgerService ledgerService;
    private final RabbitTemplate rabbitTemplate;

    public TransferSettlementService(
            AccountRepository accountRepository,
            ProcessedEventRepository processedEventRepository,
            LedgerService ledgerService,
            RabbitTemplate rabbitTemplate
    ) {
        this.accountRepository = accountRepository;
        this.processedEventRepository = processedEventRepository;
        this.ledgerService = ledgerService;
        this.rabbitTemplate = rabbitTemplate;
    }

    @Transactional
    public void settle(TransferRequestedEvent event) {
        if (processedEventRepository.existsById(event.eventId())) {
            log.info(
                    "Skipping already processed event eventId={} transferId={}",
                    event.eventId(),
                    event.transferId()
            );
            return;
        }

        Account source = accountRepository.findByIdForUpdate(event.sourceAccountId()).orElse(null);
        Account destination = accountRepository.findByIdForUpdate(event.destinationAccountId()).orElse(null);

        if (source == null || destination == null) {
            reject(event, "Conta de origem ou destino não encontrada");
            return;
        }
        if (source.getStatus() != AccountStatus.ACTIVE || destination.getStatus() != AccountStatus.ACTIVE) {
            reject(event, "Conta origem/destino não está ACTIVE");
            return;
        }
        if (source.getBalance().compareTo(event.amount()) < 0) {
            reject(event, "Saldo insuficiente");
            return;
        }

        ledgerService.recordTransfer(source, destination, event.amount(), event.transferId(), event.eventId());
        accountRepository.save(source);
        accountRepository.save(destination);

        processedEventRepository.save(new ProcessedEvent(event.eventId(), event.transferId(), "COMPLETED"));

        TransferStatusEvent completed = new TransferStatusEvent(
                event.eventId(),
                event.transferId(),
                "COMPLETED",
                null,
                event.amount(),
                event.currency(),
                event.sourceAccountId(),
                event.destinationAccountId(),
                Instant.now()
        );
        rabbitTemplate.convertAndSend(
                BankingMessaging.EXCHANGE,
                BankingMessaging.RK_TRANSFER_COMPLETED,
                completed
        );
        log.info(
                "Transfer settled COMPLETED transferId={} eventId={} amount={}",
                event.transferId(),
                event.eventId(),
                event.amount()
        );
    }

    private void reject(TransferRequestedEvent event, String reason) {
        processedEventRepository.save(new ProcessedEvent(event.eventId(), event.transferId(), "FAILED"));
        TransferStatusEvent rejected = new TransferStatusEvent(
                event.eventId(),
                event.transferId(),
                "FAILED",
                reason,
                event.amount(),
                event.currency(),
                event.sourceAccountId(),
                event.destinationAccountId(),
                Instant.now()
        );
        rabbitTemplate.convertAndSend(
                BankingMessaging.EXCHANGE,
                BankingMessaging.RK_TRANSFER_REJECTED,
                rejected
        );
        log.warn(
                "Transfer settled FAILED transferId={} eventId={} reason={}",
                event.transferId(),
                event.eventId(),
                reason
        );
    }
}
