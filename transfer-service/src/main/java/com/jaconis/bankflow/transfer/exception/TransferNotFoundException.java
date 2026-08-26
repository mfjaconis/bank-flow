package com.jaconis.bankflow.transfer.exception;

public class TransferNotFoundException extends ApiException {

    public TransferNotFoundException() {
        super("Transferência não encontrada");
    }
}
