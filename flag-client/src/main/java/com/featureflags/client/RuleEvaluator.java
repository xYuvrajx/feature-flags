package com.featureflags.client;

import java.nio.charset.StandardCharsets;
import java.util.zip.CRC32;

public final class RuleEvaluator {

    private RuleEvaluator() {}

    public static boolean isEnabled(Flag flag, FlagContext context) {
        if (flag == null || !flag.enabled()) return false;
        if (flag.rules().isEmpty()) return true;

        for (Rule rule : flag.rules()) {
            if (matches(rule, context)) return inPercent(rule, flag.key(), context.userId());
        }

        return false;
    }

    private static boolean matches(Rule rule, FlagContext context) {
        if (rule.users() != null) {
            String userId = context.userId();
            boolean listed = userId != null && rule.users().contains(userId);
            if (!listed) return false;
        }

        if (rule.attribute() != null) {
            String value = context.attributes().get(rule.attribute());
            if (value == null) return false;

            boolean listed = rule.values().contains(value);
            boolean passes = switch (rule.operator()) {
                case IN -> listed;
                case NOT_IN -> !listed;
            };
            if (!passes) return false;
        }

        return true;
    }

    private static boolean inPercent(Rule rule, String flagKey, String userId) {
        if (rule.percent() == null) return true;
        if (userId == null) return false;

        return bucket(flagKey, userId) < rule.percent();
    }

    // Same flag + same user gives the same bucket every time, so a user doesn't flip between on and off
    static int bucket(String flagKey, String userId) {
        CRC32 crc = new CRC32();
        crc.update((flagKey + ":" + userId).getBytes(StandardCharsets.UTF_8));
        return (int) (crc.getValue() % 100);
    }
}
