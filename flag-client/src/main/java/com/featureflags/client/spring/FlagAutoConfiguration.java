package com.featureflags.client.spring;

import com.featureflags.client.FlagClient;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

@AutoConfiguration
@EnableConfigurationProperties(FlagProperties.class)
public class FlagAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    FlagClient flagClient(FlagProperties properties) {
        String apiKey = properties.apiKey();
        if (apiKey == null || apiKey.isBlank()) throw new IllegalStateException("flags.api-key must be set");

        // Without flags.server-url, FlagClient uses the FLAG_SERVER_URL environment variable or the hosted server
        String serverUrl = properties.serverUrl();
        FlagClient client = serverUrl == null || serverUrl.isBlank() ? new FlagClient(apiKey) : new FlagClient(serverUrl, apiKey);
        client.start();
        return client;
    }
}
