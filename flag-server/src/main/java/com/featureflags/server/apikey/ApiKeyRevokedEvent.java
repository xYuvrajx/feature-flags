package com.featureflags.server.apikey;

import com.featureflags.server.project.Environment;

public record ApiKeyRevokedEvent(Long apiKeyId, Long projectId, Environment environment) { }
