package com.featureflags.server.sdk;

import com.featureflags.server.flag.Rule;

import java.util.List;

public final class SdkDto {

    private SdkDto() {}

    public record SdkFlagResponse(String key, boolean enabled, List<Rule> rules) { }
}
