package com.jaconis.bankflow.transfer.messaging;

import com.jaconis.bankflow.transfer.entity.AuditTransferAction;
import com.jaconis.bankflow.transfer.entity.Transfer;
import com.jaconis.bankflow.transfer.entity.TransferStatus;
import com.jaconis.bankflow.transfer.repository.TransferRepository;
import com.jaconis.bankflow.transfer.service.TransferAuditService;
import com.jaconis.bankflow.transfer.service.TransferNotificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class TransferStatusListener {

    private static final Logger log = LoggerFactory.getLogger(TransferStatusListener.class);

    private final TransferRepository transferRepository;
    private final TransferNotificationService notificationService;
    private final TransferAuditService transferAuditService;

    public TransferStatusListener(
            TransferRepository transferRepository,
            TransferNotificationService notificationService,
            TransferAuditService transferAuditService
    ) {
        this.transferRepository = transferRepository;
        this.notificationService = notificationService;
        this.transferAuditService = transferAuditService;
    }

    @RabbitListener(queues = BankingMessaging.QUEUE_TRANSFER_STATUS)
    @Transactional
    public void onStatus(TransferStatusEvent event) {
        MDC.put("eventId", event.eventId().toString());
        MDC.put("transferId", event.transferId().toString());
        try {
            log.info(
                    "Received TransferStatusEvent transferId={} status={} reason={}",
                    event.transferId(),
                    event.status(),
                    event.reason()
            );

            Transfer transfer = transferRepository.findById(event.transferId()).orElse(null);
            if (transfer == null) {
                log.warn("Transfer not found for status event transferId={}", event.transferId());
                return;
            }

            if (transfer.getStatus() != TransferStatus.PENDING) {
                log.info(
                        "Ignoring status event for non-pending transfer transferId={} currentStatus={}",
                        transfer.getId(),
                        transfer.getStatus()
                );
                return;
            }

            AuditTransferAction auditAction;
            if ("COMPLETED".equalsIgnoreCase(event.status())) {
                transfer.markCompleted();
                auditAction = AuditTransferAction.COMPLETED;
            } else {
                transfer.markFailed();
                auditAction = AuditTransferAction.FAILED;
            }
            transferRepository.save(transfer);
            transferAuditService.logStatus(transfer, event, auditAction);

            log.info(
                    "Transfer status updated transferId={} newStatus={} source={} destination={}",
                    transfer.getId(),
                    transfer.getStatus(),
                    transfer.getSourceAccountId(),
                    transfer.getDestinationAccountId()
            );

            notificationService.sendTransferResult(event, transfer);
        } finally {
            MDC.remove("eventId");
            MDC.remove("transferId");
        }
    }
}
