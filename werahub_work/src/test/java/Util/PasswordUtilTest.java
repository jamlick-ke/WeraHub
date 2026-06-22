package Util;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PasswordUtilTest {
    @Test
    void hashPasswordUsesSaltedPbkdf2Format() {
        String firstHash = PasswordUtil.hashPassword("correct horse battery staple");
        String secondHash = PasswordUtil.hashPassword("correct horse battery staple");

        assertTrue(firstHash.startsWith("pbkdf2_sha256$"));
        assertNotEquals(firstHash, secondHash);
        assertTrue(PasswordUtil.checkPassword("correct horse battery staple", firstHash));
        assertFalse(PasswordUtil.checkPassword("wrong password", firstHash));
    }

    @Test
    void checkPasswordSupportsLegacySha256Rows() {
        String legacyHash = "XohImNooBHFR0OVvjcYpJ3NgPQ1qq73WKhHvch0VQtg=";

        assertTrue(PasswordUtil.checkPassword("password", legacyHash));
        assertTrue(PasswordUtil.needsRehash(legacyHash));
    }

    @Test
    void checkPasswordTemporarilySupportsPlainTextRows() {
        assertTrue(PasswordUtil.checkPassword("old-password", "old-password"));
        assertTrue(PasswordUtil.needsRehash("old-password"));
    }

    @Test
    void hashPasswordRejectsEmptyPasswords() {
        assertThrows(IllegalArgumentException.class, () -> PasswordUtil.hashPassword(""));
    }

    @Test
    void freshPbkdf2HashesDoNotNeedRehash() {
        String hash = PasswordUtil.hashPassword("a-strong-passphrase");
        assertFalse(PasswordUtil.needsRehash(hash));
    }

    @Test
    void checkPasswordRejectsNullOrBlankStoredValues() {
        assertFalse(PasswordUtil.checkPassword("anything", null));
        assertFalse(PasswordUtil.checkPassword("anything", "   "));
    }
}
