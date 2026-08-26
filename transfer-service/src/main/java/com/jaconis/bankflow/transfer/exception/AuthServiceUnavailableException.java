package com.jaconis.bankflow.transfer.exception;

public class AuthServiceUnavailableException extends ApiException {

    public AuthServiceUnavailableException(Throwable cause) {
        super("Auth service indisponível", cause);
    }
}
