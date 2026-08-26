package com.jaconis.bankflow.transfer.service;

import com.jaconis.bankflow.transfer.client.AuthClient;
import com.jaconis.bankflow.transfer.entity.AuditTransferAction;
import com.jaconis.bankflow.transfer.entity.Transfer;
import com.jaconis.bankflow.transfer.entity.TransferStatus;
import com.jaconis.bankflow.transfer.exception.AuthServiceUnavailableException;
import com.jaconis.bankflow.transfer.exception.UserEmailNotFoundException;
import com.jaconis.bankflow.transfer.messaging.TransferEventPublisher;
import com.jaconis.bankflow.transfer.messaging.TransferStatusEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class TransferNotificationService {

    private static final Logger log = LoggerFactory.getLogger(TransferNotificationService.class);

    private final JavaMailSender mailSender;
    private final AuthClient authClient;
    private final TransferAuditService transferAuditService;
    private final String from;

    public TransferNotificationService(
            JavaMailSender mailSender,
            AuthClient authClient,
            TransferAuditService transferAuditService,
            @Value("${app.mail.from}") String from
    ) {
        this.mailSender = mailSender;
        this.authClient = authClient;
        this.transferAuditService = transferAuditService;
        this.from = from;
    }

    public void sendTransferResult(TransferStatusEvent event, Transfer transfer) {
        String email;
        try {
            email = authClient.getUserEmail(transfer.getRequestedByUserId());
        } catch (UserEmailNotFoundException | AuthServiceUnavailableException ex) {
            log.warn(
                    "Skipping email notification: could not resolve email from auth transferId={} userId={} cause={}",
                    transfer.getId(),
                    transfer.getRequestedByUserId(),
                    ex.getMessage()
            );
            transferAuditService.logEmail(
                    transfer,
                    event.eventId(),
                    AuditTransferAction.EMAIL_SKIPPED,
                    "Falha ao obter e-mail no auth: " + ex.getMessage()
            );
            return;
        }

        TransferStatus status = transfer.getStatus();
        String subject = status == TransferStatus.COMPLETED
                ? "BankFlow: transferência concluída"
                : "BankFlow: transferência não concluída";

        String body = """
                Olá,

                Sua transferência %s.

                Transferência: %s
                Valor: %s %s
                Origem: %s
                Destino: %s
                Motivo: %s

                Atenciosamente,
                BankFlow
                """.formatted(
                status == TransferStatus.COMPLETED ? "foi concluída com sucesso" : "falhou",
                event.transferId(),
                event.amount(),
                event.currency(),
                event.sourceAccountId(),
                event.destinationAccountId(),
                event.reason() == null || event.reason().isBlank() ? "-" : event.reason()
        );

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(email);
        message.setSubject(subject);
        message.setText(body);

        try {
            mailSender.send(message);
        } catch (RuntimeException ex) {
            log.error(
                    "Failed to send transfer notification email transferId={} to={}",
                    event.transferId(),
                    TransferEventPublisher.maskEmail(email),
                    ex
            );
            transferAuditService.logEmail(
                    transfer,
                    event.eventId(),
                    AuditTransferAction.EMAIL_SKIPPED,
                    "Falha no SMTP: " + ex.getMessage()
            );
            return;
        }
        transferAuditService.logEmail(
                transfer,
                event.eventId(),
                AuditTransferAction.EMAIL_SENT,
                "Notificação enviada para " + TransferEventPublisher.maskEmail(email)
        );
        log.info(
                "Transfer notification email sent transferId={} status={} to={}",
                event.transferId(),
                status,
                TransferEventPublisher.maskEmail(email)
        );
    }
}
