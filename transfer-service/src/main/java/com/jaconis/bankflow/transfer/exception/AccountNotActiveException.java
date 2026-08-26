package com.jaconis.bankflow.transfer.exception;

public class AccountNotActiveException extends ApiException {

    public AccountNotActiveException() {
        super("Conta não está ativa");
    }
}
