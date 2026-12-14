package com.capital.common;

public final class Masking {
    private Masking() {
    }

    /** 끝 두 자리만 남긴다. 예: ********11 */
    public static String tail(String value) {
        if (value == null || value.length() <= 2) {
            return "**";
        }
        return "*".repeat(value.length() - 2) + value.substring(value.length() - 2);
    }
}
