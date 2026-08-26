package com.jaconis.bankflow.transfer.client;

import com.jaconis.bankflow.transfer.exception.AuthServiceUnavailableException;
import com.jaconis.bankflow.transfer.exception.UserEmailNotFoundException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.util.UUID;

@Component
public class AuthClient {

    private final RestClient authRestClient;

    public AuthClient(@Qualifier("authRestClient") RestClient authRestClient) {
        this.authRestClient = authRestClient;
    }

    public String getUserEmail(UUID userId) {
        try {
            UserEmailView view = authRestClient.get()
                    .uri("/internal/users/{id}/email", userId)
                    .retrieve()
                    .body(UserEmailView.class);

            if (view == null || view.email() == null || view.email().isBlank()) {
                throw new UserEmailNotFoundException();
            }
            return view.email();
        } catch (RestClientResponseException ex) {
            if (ex.getStatusCode().value() == HttpStatus.NOT_FOUND.value()) {
                throw new UserEmailNotFoundException();
            }
            throw new AuthServiceUnavailableException(ex);
        } catch (RestClientException ex) {
            throw new AuthServiceUnavailableException(ex);
        }
    }
}
