package com.support.ticketassistant.domain;

import java.util.Map;

import com.support.ticketassistant.util.EnumNormalizer;

public enum Category {
    IMPORT_FAILURE,
    EXPORT_FAILURE,
    ACCOUNT_ACCESS,
    APPLICATION_CRASH,
    APPLICATION_ERROR,
    BILLING_ISSUE,
    PERFORMANCE_ISSUE,
    GENERAL_INQUIRY,
    OTHER;

    private static final Map<String, Category> ALIASES = Map.ofEntries(
            Map.entry("IMPORT_PROBLEM", IMPORT_FAILURE),
            Map.entry("IMPORT_ERROR", IMPORT_FAILURE),
            Map.entry("IMPORT_ISSUE", IMPORT_FAILURE),
            Map.entry("EXPORT_PROBLEM", EXPORT_FAILURE),
            Map.entry("EXPORT_ERROR", EXPORT_FAILURE),
            Map.entry("LOGIN_ISSUE", ACCOUNT_ACCESS),
            Map.entry("LOGIN_PROBLEM", ACCOUNT_ACCESS),
            Map.entry("ACCESS_ISSUE", ACCOUNT_ACCESS),
            Map.entry("CRASH", APPLICATION_CRASH),
            Map.entry("ERROR", APPLICATION_ERROR),
            Map.entry("BILLING", BILLING_ISSUE),
            Map.entry("BILLING_PROBLEM", BILLING_ISSUE),
            Map.entry("PERFORMANCE", PERFORMANCE_ISSUE),
            Map.entry("SLOWNESS", PERFORMANCE_ISSUE),
            Map.entry("GENERAL", GENERAL_INQUIRY),
            Map.entry("GENERAL_QUESTION", GENERAL_INQUIRY)
    );

    public static Category from(String raw) {
        String key = EnumNormalizer.toKey(raw);
        for (Category c : values()) {
            if (c.name().equals(key)) return c;
        }
        return ALIASES.getOrDefault(key, OTHER);
    }
}
