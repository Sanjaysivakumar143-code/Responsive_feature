package com.support.ticketassistant.util;

import java.util.Locale;

public final class EnumNormalizer {

    private EnumNormalizer() {}

    public static String toKey(String raw) {
        if (raw == null) return "";
        return raw.trim().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]+", "_").replaceAll("^_+|_+$", "");
    }
}
