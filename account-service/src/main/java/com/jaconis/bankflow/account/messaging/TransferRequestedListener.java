package com.jaconis.bankflow.account.messaging;

import com.jaconis.bankflow.account.service.TransferSettlementService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class TransferRequestedListener {

    private static final Logger log = LoggerFactory.getLogger(TransferRequestedListener.class);

    private final TransferSettlementService settlementService;

    public TransferRequestedListener(TransferSettlementService settlementService) {
        this.settlementService = settlementService;
    }

    @RabbitListener(queues = BankingMessaging.QUEUE_ACCOUNT_TRANSFER_REQUESTED)
    public void onRequested(TransferRequestedEvent event) {
        MDC.put("eventId", event.eventId().toString());
        MDC.put("transferId", event.transferId().toString());
        try {
            log.info(
                    "Received TransferRequested transferId={} eventId={} amount={}",
                    event.transferId(),
                    event.eventId(),
                    event.amount()
            );
            settlementService.settle(event);
        } finally {
            MDC.remove("eventId");
            MDC.remove("transferId");
        }
    }
}
