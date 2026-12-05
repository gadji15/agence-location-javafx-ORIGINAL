package utils;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class InputValidatorTest {
    @Test
    void acceptsSyntacticallyValidEmailsWithoutAnAllowedDomainList() {
        assertTrue(InputValidator.isValidEmail("  User.Name+tag@custom-company.example  "));
        assertEquals("user.name+tag@custom-company.example",
                InputValidator.normalizeEmail(" User.Name+tag@custom-company.example "));
    }

    @Test
    void rejectsMalformedEmailAddresses() {
        assertFalse(InputValidator.isValidEmail("user@@example.com"));
        assertFalse(InputValidator.isValidEmail(".user@example.com"));
        assertFalse(InputValidator.isValidEmail("user@example"));
        assertFalse(InputValidator.isValidEmail("user@-example.com"));
        assertFalse(InputValidator.isValidEmail("a".repeat(90) + "@example.com"));
    }

    @Test
    void acceptsLocalAndInternationalPhoneFormats() {
        assertTrue(InputValidator.isValidPhone("771234567"));
        assertTrue(InputValidator.isValidPhone("01 02 03 04 05"));
        assertTrue(InputValidator.isValidPhone("+221 77 123 45 67"));
        assertTrue(InputValidator.isValidPhone("00221771234567"));
        assertFalse(InputValidator.isValidPhone("phone-123"));
        assertFalse(InputValidator.isValidPhone("+221 " + "1".repeat(17)));
    }
}
