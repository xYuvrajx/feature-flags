package com.featureflags.server.flag;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

@Embeddable
public class FlagConfig {

    @Column(nullable = false)
    private boolean enabled;

    protected FlagConfig() {}

    public FlagConfig(boolean enabled) {
        this.enabled = enabled;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }
}
