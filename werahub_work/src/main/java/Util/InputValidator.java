package Util;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

public final class InputValidator {
    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}$", Pattern.CASE_INSENSITIVE);
    private static final Pattern PHONE_PATTERN = Pattern.compile("^[0-9+()\\-\\s]{7,20}$");
    private static final int MAX_SHORT_TEXT = 120;
    private static final int MAX_LONG_TEXT = 2_000;
    private static final int MIN_PASSWORD_LENGTH = 8;

    private InputValidator() {
    }

    public static Optional<String> normalizeEmail(String email) {
        String normalized = trimToNull(email);
        if (normalized == null || normalized.length() > 254 || !EMAIL_PATTERN.matcher(normalized).matches()) {
            return Optional.empty();
        }
        return Optional.of(normalized.toLowerCase(Locale.ROOT));
    }

    public static Optional<String> requiredText(String value, int maxLength) {
        String trimmed = trimToNull(value);
        if (trimmed == null || trimmed.length() > maxLength) {
            return Optional.empty();
        }
        return Optional.of(trimmed);
    }

    public static Optional<String> requiredShortText(String value) {
        return requiredText(value, MAX_SHORT_TEXT);
    }

    public static Optional<String> optionalLongText(String value) {
        String trimmed = trimToNull(value);
        if (trimmed == null) {
            return Optional.of("");
        }
        if (trimmed.length() > MAX_LONG_TEXT) {
            return Optional.empty();
        }
        return Optional.of(trimmed);
    }

    public static Optional<String> phone(String phone) {
        String trimmed = trimToNull(phone);
        if (trimmed == null || !PHONE_PATTERN.matcher(trimmed).matches()) {
            return Optional.empty();
        }
        return Optional.of(trimmed);
    }

    public static Optional<String> role(String role) {
        String normalized = trimToNull(role);
        if (normalized == null) {
            return Optional.empty();
        }

        String upper = normalized.toUpperCase(Locale.ROOT);
        if (!upper.equals("WORKER") && !upper.equals("ENTERPRISE")) {
            return Optional.empty();
        }
        return Optional.of(upper);
    }

    public static boolean isStrongPassword(String password) {
        return password != null && password.length() >= MIN_PASSWORD_LENGTH;
    }

    public static Optional<Integer> positiveInt(String value, int min, int max) {
        try {
            int parsed = Integer.parseInt(value);
            if (parsed < min || parsed > max) {
                return Optional.empty();
            }
            return Optional.of(parsed);
        } catch (NumberFormatException | NullPointerException e) {
            return Optional.empty();
        }
    }

    public static Optional<BigDecimal> positiveMoney(String value) {
        try {
            BigDecimal parsed = new BigDecimal(value);
            if (parsed.compareTo(BigDecimal.ZERO) <= 0 || parsed.scale() > 2) {
                return Optional.empty();
            }
            return Optional.of(parsed);
        } catch (NumberFormatException | NullPointerException e) {
            return Optional.empty();
        }
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
