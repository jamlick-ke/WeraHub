package Util;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class AppConfigTest {
    @Test
    void systemPropertyOverridesDefaultAndIsTrimmed() {
        String key = "WERAHUB_TEST_KEY";
        System.setProperty(key, "  configured-value  ");
        try {
            assertEquals("configured-value", AppConfig.get(key, "fallback"));
        } finally {
            System.clearProperty(key);
        }
    }

    @Test
    void blankSystemPropertyFallsBackToDefault() {
        String key = "WERAHUB_TEST_BLANK_KEY";
        System.setProperty(key, "   ");
        try {
            assertEquals("fallback", AppConfig.get(key, "fallback"));
        } finally {
            System.clearProperty(key);
        }
    }

    @Test
    void missingValueReturnsDefault() {
        assertEquals("fallback", AppConfig.get("WERAHUB_DEFINITELY_MISSING_KEY", "fallback"));
    }
}
