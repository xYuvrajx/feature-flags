package com.featureflags.client;

import java.util.Map;

public record FlagContext(String userId, Map<String, String> attributes) {

    public FlagContext {
        if (attributes == null) attributes = Map.of();
    }
}
