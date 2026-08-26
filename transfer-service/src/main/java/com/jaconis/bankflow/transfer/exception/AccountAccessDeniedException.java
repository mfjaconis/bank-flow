package com.jaconis.bankflow.transfer.exception;

public class AccountAccessDeniedException extends ApiException {

    public AccountAccessDeniedException() {
        super("Acesso negado à conta de origem");
    }
}
