package com.featureflags.client;

import java.util.Map;

public record FlagContext(String userId, Map<String, String> attributes) { }
