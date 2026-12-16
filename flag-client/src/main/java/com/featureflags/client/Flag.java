package com.featureflags.client;

import java.util.List;

public record Flag(String key, boolean enabled, List<Rule> rules) { }
