package com.jaconis.bankflow.account.service;

import com.jaconis.bankflow.account.entity.Account;
import com.jaconis.bankflow.account.entity.LedgerEntry;
import com.jaconis.bankflow.account.entity.LedgerEntryType;
import com.jaconis.bankflow.account.repository.LedgerEntryRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.UUID;

@Service
public class LedgerService {

    private static final Logger log = LoggerFactory.getLogger(LedgerService.class);

    private final LedgerEntryRepository ledgerEntryRepository;

    public LedgerService(LedgerEntryRepository ledgerEntryRepository) {
        this.ledgerEntryRepository = ledgerEntryRepository;
    }

    public void recordTransfer(
            Account source,
            Account destination,
            BigDecimal amount,
            UUID transferId,
            UUID eventId
    ) {
        postEntry(
                source,
                LedgerEntryType.DEBIT,
                amount,
                transferId,
                eventId,
                "Transferência enviada"
        );
        postEntry(
                destination,
                LedgerEntryType.CREDIT,
                amount,
                transferId,
                eventId,
                "Transferência recebida"
        );
        log.info(
                "Ledger transfer recorded transferId={} eventId={} source={} destination={} amount={}",
                transferId,
                eventId,
                source.getId(),
                destination.getId(),
                amount
        );
    }

    private void postEntry(
            Account account,
            LedgerEntryType entryType,
            BigDecimal amount,
            UUID transferId,
            UUID eventId,
            String description
    ) {
        switch (entryType) {
            case DEBIT -> account.debit(amount);
            case CREDIT -> account.credit(amount);
        }
        BigDecimal balanceAfter = account.getBalance();

        ledgerEntryRepository.save(new LedgerEntry(
                account.getId(),
                transferId,
                eventId,
                entryType,
                amount,
                balanceAfter,
                account.getCurrency(),
                description
        ));
    }
}
