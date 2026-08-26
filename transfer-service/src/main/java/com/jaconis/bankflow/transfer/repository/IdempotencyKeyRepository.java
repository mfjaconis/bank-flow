package com.jaconis.bankflow.transfer.repository;

import com.jaconis.bankflow.transfer.entity.IdempotencyKeyEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IdempotencyKeyRepository extends JpaRepository<IdempotencyKeyEntity, String> {
}
