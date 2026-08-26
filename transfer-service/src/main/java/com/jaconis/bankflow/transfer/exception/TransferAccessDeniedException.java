package com.jaconis.bankflow.transfer.exception;

public class TransferAccessDeniedException extends ApiException {

    public TransferAccessDeniedException() {
        super("Acesso negado a esta transferência");
    }
}
