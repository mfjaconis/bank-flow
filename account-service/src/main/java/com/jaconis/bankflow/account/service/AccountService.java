package com.jaconis.bankflow.account.service;

import com.jaconis.bankflow.account.dto.AccountExistsResponse;
import com.jaconis.bankflow.account.dto.AccountResponse;
import com.jaconis.bankflow.account.dto.BalanceResponse;
import com.jaconis.bankflow.account.dto.CreateAccountRequest;
import com.jaconis.bankflow.account.dto.LedgerEntryResponse;
import com.jaconis.bankflow.account.entity.Account;
import com.jaconis.bankflow.account.exception.AccountAccessDeniedException;
import com.jaconis.bankflow.account.exception.AccountNotFoundException;
import com.jaconis.bankflow.account.repository.AccountRepository;
import com.jaconis.bankflow.account.repository.LedgerEntryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class AccountService {

    private final AccountRepository accountRepository;
    private final LedgerEntryRepository ledgerEntryRepository;

    public AccountService(AccountRepository accountRepository, LedgerEntryRepository ledgerEntryRepository) {
        this.accountRepository = accountRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
    }

    @Transactional
    public AccountResponse create(UUID userId, CreateAccountRequest request) {
        Account account = new Account(userId, request.currencyOrDefault());
        Account saved = accountRepository.save(account);
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public AccountResponse getById(UUID accountId, UUID requesterId) {
        Account account = findOwnedAccount(accountId, requesterId);
        return toResponse(account);
    }

    @Transactional(readOnly = true)
    public BalanceResponse getBalance(UUID accountId, UUID requesterId) {
        Account account = findOwnedAccount(accountId, requesterId);
        return new BalanceResponse(account.getId(), account.getBalance(), account.getCurrency());
    }

    @Transactional(readOnly = true)
    public AccountExistsResponse exists(UUID accountId) {
        return accountRepository.findById(accountId)
                .map(account -> new AccountExistsResponse(true, account.getStatus()))
                .orElseGet(() -> new AccountExistsResponse(false, null));
    }

    @Transactional(readOnly = true)
    public List<LedgerEntryResponse> getStatement(UUID accountId, UUID requesterId) {
        findOwnedAccount(accountId, requesterId);
        return ledgerEntryRepository.findByAccountIdOrderByCreatedAtDesc(accountId).stream()
                .map(entry -> new LedgerEntryResponse(
                        entry.getId(),
                        entry.getTransferId(),
                        entry.getEventId(),
                        entry.getEntryType(),
                        entry.getAmount(),
                        entry.getBalanceAfter(),
                        entry.getCurrency(),
                        entry.getDescription(),
                        entry.getCreatedAt()
                ))
                .toList();
    }

    private Account findOwnedAccount(UUID accountId, UUID requesterId) {
        Account account = accountRepository.findById(accountId)
                .orElseThrow(AccountNotFoundException::new);

        if (!account.isOwnedBy(requesterId)) {
            throw new AccountAccessDeniedException();
        }

        return account;
    }

    private static AccountResponse toResponse(Account account) {
        return new AccountResponse(
                account.getId(),
                account.getUserId(),
                account.getStatus(),
                account.getCurrency(),
                account.getCreatedAt()
        );
    }
}
