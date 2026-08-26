package com.jaconis.bankflow.transfer.messaging;

public final class BankingMessaging {

    public static final String EXCHANGE = "banking.events";

    public static final String RK_TRANSFER_REQUESTED = "transfer.requested";
    public static final String RK_TRANSFER_COMPLETED = "transfer.completed";
    public static final String RK_TRANSFER_REJECTED = "transfer.rejected";

    public static final String QUEUE_ACCOUNT_TRANSFER_REQUESTED = "account.transfer.requested";
    public static final String QUEUE_TRANSFER_STATUS = "transfer.status";

    public static final String QUEUE_ACCOUNT_TRANSFER_REQUESTED_DLQ = QUEUE_ACCOUNT_TRANSFER_REQUESTED + ".dlq";
    public static final String QUEUE_TRANSFER_STATUS_DLQ = QUEUE_TRANSFER_STATUS + ".dlq";

    private BankingMessaging() {
    }
}
