package Util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class InputValidatorTest {
    @Test
    void normalizeEmailTrimsAndLowercasesValidEmail() {
        assertEquals(
                "worker@example.com",
                InputValidator.normalizeEmail(" Worker@Example.COM ").orElseThrow());
    }

    @Test
    void normalizeEmailRejectsInvalidEmail() {
        assertFalse(InputValidator.normalizeEmail("not-an-email").isPresent());
        assertFalse(InputValidator.normalizeEmail("").isPresent());
    }

    @Test
    void roleAllowsKnownValuesOnly() {
        assertEquals("WORKER", InputValidator.role("worker").orElseThrow());
        assertEquals("ENTERPRISE", InputValidator.role("ENTERPRISE").orElseThrow());
        assertFalse(InputValidator.role("admin").isPresent());
    }

    @Test
    void positiveMoneyRequiresPositiveValueWithTwoDecimalsAtMost() {
        assertEquals(new BigDecimal("1500.50"), InputValidator.positiveMoney("1500.50").orElseThrow());
        assertFalse(InputValidator.positiveMoney("-1").isPresent());
        assertFalse(InputValidator.positiveMoney("10.123").isPresent());
    }

    @Test
    void passwordPolicyRequiresAtLeastEightCharacters() {
        assertTrue(InputValidator.isStrongPassword("12345678"));
        assertFalse(InputValidator.isStrongPassword("1234567"));
        assertFalse(InputValidator.isStrongPassword(null));
    }

    @Test
    void phoneAcceptsCommonFormatsAndRejectsGarbage() {
        assertTrue(InputValidator.phone("+254 712 345 678").isPresent());
        assertFalse(InputValidator.phone("123").isPresent());
        assertFalse(InputValidator.phone("not-a-phone").isPresent());
    }

    @Test
    void requiredShortTextEnforcesLengthBound() {
        assertTrue(InputValidator.requiredShortText("Nairobi").isPresent());
        assertFalse(InputValidator.requiredShortText(" ").isPresent());
        assertFalse(InputValidator.requiredShortText("x".repeat(121)).isPresent());
    }

    @Test
    void optionalLongTextDefaultsToEmptyAndCapsLength() {
        assertEquals("", InputValidator.optionalLongText(null).orElseThrow());
        assertEquals("hello", InputValidator.optionalLongText("  hello  ").orElseThrow());
        assertFalse(InputValidator.optionalLongText("x".repeat(2001)).isPresent());
    }

    @Test
    void positiveIntHonoursInclusiveBounds() {
        assertEquals(5, InputValidator.positiveInt("5", 1, 10).orElseThrow());
        assertFalse(InputValidator.positiveInt("0", 1, 10).isPresent());
        assertFalse(InputValidator.positiveInt("11", 1, 10).isPresent());
        assertFalse(InputValidator.positiveInt("abc", 1, 10).isPresent());
    }
}
