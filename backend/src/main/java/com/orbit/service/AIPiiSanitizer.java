package com.orbit.service;

import com.orbit.entity.User;
import org.springframework.stereotype.Component;
import java.util.regex.Pattern;

/** Conservative text minimization for the provider boundary. Never mutates the stored task. */
@Component
public class AIPiiSanitizer {
    private static final Pattern EMAIL = Pattern.compile("[\\p{L}\\p{N}._%+\\-]+@[\\p{L}\\p{N}.\\-]+\\.[\\p{L}]{2,}");
    private static final Pattern PHONE = Pattern.compile("(?<![\\p{L}\\d])(?:\\+\\d{1,3}[ .()\\-]*)?(?:0|\\+?84)[ .()\\-]*(?:\\d[ .()\\-]*){8,10}\\d(?!\\d)");
    private static final Pattern INTERNATIONAL_PHONE = Pattern.compile("(?<!\\w)\\+(?:\\d[ .()\\-]*){8,14}\\d(?!\\d)");
    private static final Pattern IDENTIFIER = Pattern.compile("(?<!\\w)(?:\\d[ \\-]?){8,18}\\d(?!\\w)");
    private static final Pattern IBAN = Pattern.compile("(?i)\\b[A-Z]{2}\\d{2}(?:[ ]?[A-Z0-9]){11,30}\\b");
    private static final Pattern TAGGED_ID = Pattern.compile("(?iuU)(\\b(?:CCCD|CMND|passport|hộ chiếu|số tài khoản|STK|account number|tax id|MST)\\s*[:#=]?\\s*)[\\p{L}\\d][\\p{L}\\d \\-]{3,35}");
    private static final Pattern ADDRESS_LABEL = Pattern.compile("(?iuU)(\\b(?:địa chỉ|address|đ/c)\\s*[:=]\\s*)[^\\r\\n;]+");
    private static final Pattern STREET = Pattern.compile("(?iuU)(?<!\\w)\\d{1,5}[A-Z]?(?:/\\d+)*\\s+(?:đường|phố|ngõ|ngách|hẻm|street|road)\\s+[^\\r\\n;]+");
    private static final Pattern ENGLISH_STREET = Pattern.compile("(?iuU)(?<!\\w)\\d{1,5}\\s+(?:[\\p{L}.'-]+\\s+){1,5}(?:street|road|avenue|lane|drive|boulevard|st\\.|rd\\.)\\b[^\\r\\n;]*");
    private static final Pattern NAMED_STREET = Pattern.compile("(?uU)(?<!\\w)\\d{1,5}[A-Za-z]?(?:/\\d+)*\\s+(?:\\p{Lu}[\\p{L}.'-]+\\s+){1,4}\\p{Lu}[\\p{L}.'-]+(?=,|$)[^\\r\\n;]*");
    private static final Pattern PERSON_LABEL = Pattern.compile("(?iuU)(\\b(?:họ tên|full name|người nhận|recipient|liên hệ|contact person)\\s*[:=]\\s*)[^,;\\r\\n]+");
    private static final Pattern COORDINATES = Pattern.compile("(?<!\\d)-?\\d{1,2}\\.\\d{4,}\\s*,\\s*-?\\d{1,3}\\.\\d{4,}(?!\\d)");

    private static final Pattern IPV4 = Pattern.compile("(?<![\\w.])(?:(?:25[0-5]|2[0-4]\\d|1?\\d{1,2})\\.){3}(?:25[0-5]|2[0-4]\\d|1?\\d{1,2})(?![\\w.])");

    public String sanitize(String input, User owner) {
        if (input == null) return "";
        String text = input;
        if (owner != null) {
            if (owner.getId() != null) text = redactKnown(text, owner.getId().toString(), "[IDENTIFIER]");
            text = redactKnown(text, owner.getEmail(), "[EMAIL]");
            text = redactKnown(text, owner.getDisplayName(), "[PERSON]");
        }
        text = EMAIL.matcher(text).replaceAll("[EMAIL]");
        text = ADDRESS_LABEL.matcher(text).replaceAll("$1[ADDRESS]");
        text = STREET.matcher(text).replaceAll("[ADDRESS]");
        text = ENGLISH_STREET.matcher(text).replaceAll("[ADDRESS]");
        text = NAMED_STREET.matcher(text).replaceAll("[ADDRESS]");
        text = PERSON_LABEL.matcher(text).replaceAll("$1[PERSON]");
        text = COORDINATES.matcher(text).replaceAll("[LOCATION]");
        text = IPV4.matcher(text).replaceAll("[IP_ADDRESS]");
        text = IBAN.matcher(text).replaceAll("[ACCOUNT]");
        text = INTERNATIONAL_PHONE.matcher(text).replaceAll("[PHONE]");
        text = PHONE.matcher(text).replaceAll("[PHONE]");
        text = TAGGED_ID.matcher(text).replaceAll("$1[IDENTIFIER]");
        return IDENTIFIER.matcher(text).replaceAll("[IDENTIFIER]");
    }

    private String redactKnown(String text, String value, String replacement) {
        if (value == null || value.trim().length() < 2) return text;
        return Pattern.compile("(?iuU)(?<![\\p{L}\\p{N}])" + Pattern.quote(value.trim()) + "(?![\\p{L}\\p{N}])")
            .matcher(text).replaceAll(java.util.regex.Matcher.quoteReplacement(replacement));
    }
}
