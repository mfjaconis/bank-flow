package com.jaconis.bankflow.transfer.exception;

public class UserEmailNotFoundException extends ApiException {

    public UserEmailNotFoundException() {
        super("E-mail do usuário não encontrado");
    }
}
