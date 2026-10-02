package com.learn.rest.hellogui.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

/**
 * Configures the {@link RestClient} used by the BFF proxy to reach the
 * Employee API microservice. The base URL is supplied via the
 * {@code api.base-url} property (see application.properties).
 */
@Configuration
public class RestClientConfig {

    @Bean
    public RestClient apiRestClient(@Value("${api.base-url}") String baseUrl) {
        return RestClient.create(baseUrl);
    }
}
