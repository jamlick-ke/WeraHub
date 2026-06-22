package Util;

import java.util.Objects;

/**
 * Centralized runtime configuration.
 *
 * <p>Values can be supplied as JVM system properties first, then environment variables. This keeps
 * secrets out of source control and still makes local development straightforward.
 */
public final class AppConfig {
    public static final String DB_URL_KEY = "WERAHUB_DB_URL";
    public static final String DB_USER_KEY = "WERAHUB_DB_USER";
    public static final String DB_PASSWORD_KEY = "WERAHUB_DB_PASSWORD";

    private static final String DEFAULT_DB_URL = "jdbc:oracle:thin:@//localhost:1521/ORCLPDB";
    private static final String DEFAULT_DB_USER = "jeff";
    private static final String DEFAULT_DB_PASSWORD = "";

    private AppConfig() {
    }

    public static String dbUrl() {
        return get(DB_URL_KEY, DEFAULT_DB_URL);
    }

    public static String dbUser() {
        return get(DB_USER_KEY, DEFAULT_DB_USER);
    }

    public static String dbPassword() {
        return get(DB_PASSWORD_KEY, DEFAULT_DB_PASSWORD);
    }

    static String get(String key, String defaultValue) {
        String systemValue = System.getProperty(key);
        if (hasText(systemValue)) {
            return systemValue.trim();
        }

        String envValue = System.getenv(key);
        if (hasText(envValue)) {
            return envValue.trim();
        }

        return Objects.requireNonNull(defaultValue, "defaultValue");
    }

    private static boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }
}
