package com.loandemo.common.money;

import java.util.Map;

public final class Currencies {

    public static final String PHP = "PHP";
    public static final String USD = "USD";
    public static final String CNY = "CNY";

    private static final Map<String, Integer> SCALES = Map.of(
            PHP, 2,
            USD, 2,
            CNY, 2
    );

    private Currencies() {
    }

    public static int scale(String currency) {
        Integer scale = SCALES.get(currency);
        if (scale == null) {
            throw new IllegalArgumentException("Unsupported currency: " + currency);
        }
        return scale;
    }
}
