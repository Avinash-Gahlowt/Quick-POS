package com.pos.tenancy;

import java.util.regex.Pattern;

public final class GstinValidator {
    private static final Pattern GSTIN_PATTERN = Pattern.compile("^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z][1-9A-Z]Z[0-9A-Z]$");

    private GstinValidator() {}

    public static boolean isValid(String gstin, String tenantStateCode) {
        if (gstin == null || gstin.length() != 15 || tenantStateCode == null) return false;
        if (!GSTIN_PATTERN.matcher(gstin).matches()) return false;
        if (!gstin.substring(0, 2).equals(tenantStateCode)) return false;
        return checksumMatches(gstin);
    }

    private static boolean checksumMatches(String gstin) {
        String chars = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ";
        int sum = 0;
        for (int i = 0; i < 14; i++) {
            int factor = i % 2 == 0 ? 1 : 2;
            int value = chars.indexOf(gstin.charAt(i));
            int digit = factor * value;
            sum += digit / 36 + digit % 36;
        }
        int expectedIndex = (36 - sum % 36) % 36;
        return gstin.charAt(14) == chars.charAt(expectedIndex);
    }
}
