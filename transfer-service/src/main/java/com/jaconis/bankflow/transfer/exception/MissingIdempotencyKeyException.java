package com.jaconis.bankflow.transfer.exception;

public class MissingIdempotencyKeyException extends ApiException {

    public MissingIdempotencyKeyException() {
        super("Header Idempotency-Key é obrigatório");
    }
}
