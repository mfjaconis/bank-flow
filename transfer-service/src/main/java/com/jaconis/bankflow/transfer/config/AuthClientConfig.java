package com.jaconis.bankflow.transfer.config;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
public class AuthClientConfig {

    public static final String INTERNAL_API_KEY_HEADER = "X-Internal-Api-Key";

    @Bean
    @Qualifier("authRestClient")
    RestClient authRestClient(
            RestClient.Builder builder,
            @Value("${app.auth-service.base-url}") String baseUrl,
            @Value("${app.auth-service.internal-api-key}") String internalApiKey
    ) {
        return builder
                .baseUrl(baseUrl)
                .defaultHeader(INTERNAL_API_KEY_HEADER, internalApiKey)
                .build();
    }
}
