package com.featureflags.server.flag;

import com.featureflags.server.project.Environment;

public record FlagChangedEvent(Long projectId, Environment environment) { }
