package com.jaconis.bankflow.transfer.exception;

public class SameAccountTransferException extends ApiException {

    public SameAccountTransferException() {
        super("Conta de origem e destino devem ser diferentes");
    }
}
