package com.jaconis.bankflow.account.service;

import com.jaconis.bankflow.account.entity.Account;
import com.jaconis.bankflow.account.entity.LedgerEntry;
import com.jaconis.bankflow.account.entity.LedgerEntryType;
import com.jaconis.bankflow.account.repository.LedgerEntryRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class LedgerServiceTest {

    @Mock
    LedgerEntryRepository ledgerEntryRepository;

    @InjectMocks
    LedgerService ledgerService;

    @Test
    void recordTransfer_persistsDebitAndCreditEntries() {
        UUID sourceId = UUID.randomUUID();
        UUID destId = UUID.randomUUID();
        UUID transferId = UUID.randomUUID();
        UUID eventId = UUID.randomUUID();

        Account source = new Account(UUID.randomUUID(), "BRL");
        ReflectionTestUtils.setField(source, "id", sourceId);
        source.credit(new BigDecimal("200.00"));

        Account destination = new Account(UUID.randomUUID(), "BRL");
        ReflectionTestUtils.setField(destination, "id", destId);

        ledgerService.recordTransfer(source, destination, new BigDecimal("50.00"), transferId, eventId);

        assertEquals(new BigDecimal("150.00"), source.getBalance());
        assertEquals(new BigDecimal("50.00"), destination.getBalance());

        ArgumentCaptor<LedgerEntry> captor = ArgumentCaptor.forClass(LedgerEntry.class);
        verify(ledgerEntryRepository, org.mockito.Mockito.times(2)).save(captor.capture());

        LedgerEntry debit = captor.getAllValues().get(0);
        LedgerEntry credit = captor.getAllValues().get(1);

        assertEquals(LedgerEntryType.DEBIT, debit.getEntryType());
        assertEquals(sourceId, debit.getAccountId());
        assertEquals(new BigDecimal("150.00"), debit.getBalanceAfter());

        assertEquals(LedgerEntryType.CREDIT, credit.getEntryType());
        assertEquals(destId, credit.getAccountId());
        assertEquals(new BigDecimal("50.00"), credit.getBalanceAfter());
    }
}
