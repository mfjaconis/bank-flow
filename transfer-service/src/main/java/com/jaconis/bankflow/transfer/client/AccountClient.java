package com.jaconis.bankflow.transfer.client;

import com.jaconis.bankflow.transfer.exception.AccountAccessDeniedException;
import com.jaconis.bankflow.transfer.exception.AccountNotFoundException;
import com.jaconis.bankflow.transfer.exception.AccountServiceUnavailableException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.util.UUID;

@Component
public class AccountClient {

    public static final String USER_ID_HEADER = "X-User-Id";

    private final RestClient accountRestClient;

    public AccountClient(@Qualifier("accountRestClient") RestClient accountRestClient) {
        this.accountRestClient = accountRestClient;
    }

    public AccountView getOwnedAccount(UUID accountId, UUID userId) {
        try {
            AccountView account = accountRestClient.get()
                    .uri("/accounts/{id}", accountId)
                    .header(USER_ID_HEADER, userId.toString())
                    .retrieve()
                    .body(AccountView.class);

            if (account == null || account.id() == null) {
                throw new AccountNotFoundException();
            }
            return account;
        } catch (RestClientResponseException ex) {
            if (ex.getStatusCode().value() == HttpStatus.NOT_FOUND.value()) {
                throw new AccountNotFoundException();
            }
            if (ex.getStatusCode().value() == HttpStatus.FORBIDDEN.value()) {
                throw new AccountAccessDeniedException();
            }
            throw new AccountServiceUnavailableException(ex);
        } catch (RestClientException ex) {
            throw new AccountServiceUnavailableException(ex);
        }
    }

    public AccountExistsView getAccountExists(UUID accountId) {
        try {
            AccountExistsView view = accountRestClient.get()
                    .uri("/accounts/{id}/exists", accountId)
                    .retrieve()
                    .body(AccountExistsView.class);

            if (view == null) {
                throw new AccountServiceUnavailableException(null);
            }
            return view;
        } catch (RestClientResponseException ex) {
            throw new AccountServiceUnavailableException(ex);
        } catch (RestClientException ex) {
            throw new AccountServiceUnavailableException(ex);
        }
    }
}
