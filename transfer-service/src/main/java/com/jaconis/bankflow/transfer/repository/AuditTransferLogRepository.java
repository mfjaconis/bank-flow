package com.jaconis.bankflow.transfer.repository;

import com.jaconis.bankflow.transfer.entity.AuditTransferLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface AuditTransferLogRepository extends JpaRepository<AuditTransferLog, UUID> {
}
