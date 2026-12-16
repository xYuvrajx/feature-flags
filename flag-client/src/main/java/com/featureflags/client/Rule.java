package com.featureflags.client;

import java.util.List;

public record Rule(
        List<String> users,
        String attribute,
        Operator operator,
        List<String> values,
        Integer percent
) {

    public enum Operator {
        IN,
        NOT_IN
    }
}
