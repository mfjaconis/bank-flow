package com.jaconis.bankflow.transfer.exception;

public class IdempotencyConflictException extends ApiException {

    public IdempotencyConflictException() {
        super("Idempotency-Key já usada com corpo diferente");
    }
}
