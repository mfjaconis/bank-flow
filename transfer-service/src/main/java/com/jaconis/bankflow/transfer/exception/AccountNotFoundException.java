package com.jaconis.bankflow.transfer.exception;

public class AccountNotFoundException extends ApiException {

    public AccountNotFoundException() {
        super("Conta não encontrada");
    }
}
