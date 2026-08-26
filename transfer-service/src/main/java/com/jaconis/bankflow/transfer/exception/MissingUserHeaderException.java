package com.jaconis.bankflow.transfer.exception;

public class MissingUserHeaderException extends ApiException {

    public MissingUserHeaderException() {
        super("Header X-User-Id é obrigatório");
    }
}
