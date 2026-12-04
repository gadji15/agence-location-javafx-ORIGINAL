package utils;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PasswordUtilTest {

    @Test
    void hashesNewPasswordsAndVerifiesThem() {
        String hash = PasswordUtil.hash("safe-test-password");

        assertTrue(PasswordUtil.isBcryptHash(hash));
        assertTrue(PasswordUtil.matches("safe-test-password", hash));
        assertFalse(PasswordUtil.matches("wrong-password", hash));
        assertFalse(PasswordUtil.needsRehash(hash));
    }

    @Test
    void acceptsLegacyPlaintextOnlyForUpgrade() {
        assertTrue(PasswordUtil.matches("legacy-password", "legacy-password"));
        assertFalse(PasswordUtil.matches("wrong-password", "legacy-password"));
        assertTrue(PasswordUtil.needsRehash("legacy-password"));
    }

    @Test
    void verifiesPasswordsInTheDemoDatabaseSeed() {
        assertTrue(PasswordUtil.matches(
                "admin123",
                "$2a$10$g9mTofk5456VknMmvdQRKO.O5B55.b5fBmtR5ofyf2LP2tfn17wZi"
        ));
        assertTrue(PasswordUtil.matches(
                "client123",
                "$2a$10$3Xi3OJBPxTuyn9OvUfxJ5ez3vBW7nan35y33iujrrEh2Tq6a1KyZ."
        ));
    }
}
