package com.jaconis.bankflow.transfer.exception;

public class AccountServiceUnavailableException extends ApiException {

    public AccountServiceUnavailableException(Throwable cause) {
        super("Account service indisponível", cause);
    }
}
