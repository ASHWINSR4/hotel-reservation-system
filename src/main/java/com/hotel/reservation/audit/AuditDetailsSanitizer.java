package com.hotel.reservation.audit;

import java.util.regex.Pattern;

/**
 * A safety net that masks things that look like secrets before an entry is stored. It cannot
 * recognise every secret (a bare password looks like any other word), so callers must still never
 * pass passwords, hashes, tokens or card data.
 */
final class AuditDetailsSanitizer {

    static final String MASK = "[removed]";

    private static final Pattern[] SECRETS = {
        // "password=...", "token: ...", "cvv=..." and similar, up to the next space
        Pattern.compile("(?i)(password|passwd|pwd|secret|token|cvv|cvc)\\s*[=:]\\s*\\S+"),
        // BCrypt hashes
        Pattern.compile("\\$2[abxy]?\\$\\d{2}\\$[./A-Za-z0-9]{20,}"),
        // Card numbers: 13 to 19 digits, optionally separated by spaces or dashes
        Pattern.compile("(?<!\\d)\\d(?:[ -]?\\d){12,18}(?!\\d)"),
        // Long unbroken strings such as reset tokens, session ids, API keys and hex hashes
        Pattern.compile("[A-Za-z0-9_+/=-]{32,}")
    };

    private AuditDetailsSanitizer() {
    }

    static String sanitize(String text) {
        if (text == null) {
            return null;
        }
        String result = text;
        for (Pattern secret : SECRETS) {
            result = secret.matcher(result).replaceAll(MASK);
        }
        return result;
    }
}
