package com.jaconis.bankflow.account.messaging;

public final class BankingMessaging {

    public static final String EXCHANGE = "banking.events";

    public static final String RK_TRANSFER_REQUESTED = "transfer.requested";
    public static final String RK_TRANSFER_COMPLETED = "transfer.completed";
    public static final String RK_TRANSFER_REJECTED = "transfer.rejected";

    public static final String QUEUE_ACCOUNT_TRANSFER_REQUESTED = "account.transfer.requested";
    public static final String QUEUE_ACCOUNT_TRANSFER_REQUESTED_DLQ = QUEUE_ACCOUNT_TRANSFER_REQUESTED + ".dlq";

    private BankingMessaging() {
    }
}
