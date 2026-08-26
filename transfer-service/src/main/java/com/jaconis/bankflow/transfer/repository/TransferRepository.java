package com.jaconis.bankflow.transfer.repository;

import com.jaconis.bankflow.transfer.entity.Transfer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface TransferRepository extends JpaRepository<Transfer, UUID> {
}
