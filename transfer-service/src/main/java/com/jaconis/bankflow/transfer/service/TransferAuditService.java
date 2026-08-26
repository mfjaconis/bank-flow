package com.jaconis.bankflow.transfer.service;

import com.jaconis.bankflow.transfer.entity.AuditTransferAction;
import com.jaconis.bankflow.transfer.entity.AuditTransferLog;
import com.jaconis.bankflow.transfer.entity.Transfer;
import com.jaconis.bankflow.transfer.messaging.TransferStatusEvent;
import com.jaconis.bankflow.transfer.repository.AuditTransferLogRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class TransferAuditService {

    private static final Logger log = LoggerFactory.getLogger(TransferAuditService.class);

    private final AuditTransferLogRepository auditTransferLogRepository;

    public TransferAuditService(AuditTransferLogRepository auditTransferLogRepository) {
        this.auditTransferLogRepository = auditTransferLogRepository;
    }

    @Transactional
    public void logCreated(Transfer transfer, UUID eventId) {
        persist(new AuditTransferLog(
                transfer.getId(),
                eventId,
                AuditTransferAction.CREATED,
                transfer.getSourceAccountId(),
                transfer.getDestinationAccountId(),
                transfer.getAmount(),
                transfer.getCurrency(),
                transfer.getRequestedByUserId(),
                "Transferência criada como PENDING"
        ));
        log.info(
                "Audit CREATED transferId={} source={} destination={} amount={} eventId={}",
                transfer.getId(),
                transfer.getSourceAccountId(),
                transfer.getDestinationAccountId(),
                transfer.getAmount(),
                eventId
        );
    }

    @Transactional
    public void logStatus(Transfer transfer, TransferStatusEvent event, AuditTransferAction action) {
        persist(new AuditTransferLog(
                transfer.getId(),
                event.eventId(),
                action,
                transfer.getSourceAccountId(),
                transfer.getDestinationAccountId(),
                transfer.getAmount(),
                transfer.getCurrency(),
                transfer.getRequestedByUserId(),
                event.reason()
        ));
        log.info(
                "Audit {} transferId={} source={} destination={} amount={} reason={}",
                action,
                transfer.getId(),
                transfer.getSourceAccountId(),
                transfer.getDestinationAccountId(),
                transfer.getAmount(),
                event.reason()
        );
    }

    @Transactional
    public void logEmail(Transfer transfer, UUID eventId, AuditTransferAction action, String detail) {
        persist(new AuditTransferLog(
                transfer.getId(),
                eventId,
                action,
                transfer.getSourceAccountId(),
                transfer.getDestinationAccountId(),
                transfer.getAmount(),
                transfer.getCurrency(),
                transfer.getRequestedByUserId(),
                detail
        ));
        log.info(
                "Audit {} transferId={} source={} destination={} detail={}",
                action,
                transfer.getId(),
                transfer.getSourceAccountId(),
                transfer.getDestinationAccountId(),
                detail
        );
    }

    private void persist(AuditTransferLog entry) {
        auditTransferLogRepository.save(entry);
    }
}
