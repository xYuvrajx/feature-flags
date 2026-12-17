package com.featureflags.client.spring;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("flags")
public record FlagProperties(String apiKey, String serverUrl) { }
