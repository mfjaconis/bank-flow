package com.jaconis.bankflow.transfer.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Component
public class TransferEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(TransferEventPublisher.class);

    private final RabbitTemplate rabbitTemplate;

    public TransferEventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void publishRequestedAfterCommit(TransferRequestedEvent event) {
        Runnable publish = () -> {
            MDC.put("eventId", event.eventId().toString());
            MDC.put("transferId", event.transferId().toString());
            try {
                rabbitTemplate.convertAndSend(
                        BankingMessaging.EXCHANGE,
                        BankingMessaging.RK_TRANSFER_REQUESTED,
                        event
                );
                log.info(
                        "Published TransferRequested transferId={} eventId={} amount={} source={} destination={}",
                        event.transferId(),
                        event.eventId(),
                        event.amount(),
                        event.sourceAccountId(),
                        event.destinationAccountId()
                );
            } finally {
                MDC.remove("eventId");
                MDC.remove("transferId");
            }
        };

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    publish.run();
                }
            });
        } else {
            publish.run();
        }
    }

    public static String maskEmail(String email) {
        if (email == null || email.isBlank() || !email.contains("@")) {
            return "***";
        }
        int at = email.indexOf('@');
        String local = email.substring(0, at);
        String domain = email.substring(at);
        if (local.length() <= 2) {
            return "*".repeat(local.length()) + domain;
        }
        return local.charAt(0) + "***" + local.charAt(local.length() - 1) + domain;
    }
}
