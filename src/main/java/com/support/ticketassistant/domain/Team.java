package com.support.ticketassistant.domain;

import com.support.ticketassistant.util.EnumNormalizer;

import java.util.Map;

public enum Team {
    IMPORT_ENGINEERING,
    ACCOUNT_SECURITY,
    PLATFORM_ENGINEERING,
    BILLING,
    GENERAL_SUPPORT;

    private static final Map<String, Team> ALIASES = Map.ofEntries(
            Map.entry("IMPORT_TEAM", IMPORT_ENGINEERING),
            Map.entry("IMPORT", IMPORT_ENGINEERING),
            Map.entry("SECURITY", ACCOUNT_SECURITY),
            Map.entry("ACCOUNT_TEAM", ACCOUNT_SECURITY),
            Map.entry("PLATFORM", PLATFORM_ENGINEERING),
            Map.entry("ENGINEERING", PLATFORM_ENGINEERING),
            Map.entry("BILLING_TEAM", BILLING),
            Map.entry("FINANCE", BILLING),
            Map.entry("SUPPORT", GENERAL_SUPPORT),
            Map.entry("GENERAL", GENERAL_SUPPORT)
    );

    public static Team from(String raw) {
        String key = EnumNormalizer.toKey(raw);
        for (Team t : values()) {
            if (t.name().equals(key)) return t;
        }
        return ALIASES.getOrDefault(key, GENERAL_SUPPORT);
    }
}
