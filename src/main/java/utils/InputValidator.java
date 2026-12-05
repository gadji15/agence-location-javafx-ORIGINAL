package utils;

import java.util.Locale;
import java.util.regex.Pattern;

public final class InputValidator {
    private static final Pattern LOCAL_EMAIL_PART =
            Pattern.compile("^[A-Za-z0-9!#$%&'*+/=?^_`{|}~.-]+$");
    private static final Pattern PHONE_SEPARATORS = Pattern.compile("[\\s().-]");

    private InputValidator() {}

    public static String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    public static boolean isValidEmail(String email) {
        if (email == null) {
            return false;
        }

        String value = email.trim();
        if (value.length() > 100) {
            return false;
        }
        int at = value.indexOf('@');
        if (at <= 0 || at != value.lastIndexOf('@') || at > 64 || at == value.length() - 1) {
            return false;
        }

        String localPart = value.substring(0, at);
        if (!LOCAL_EMAIL_PART.matcher(localPart).matches()
                || localPart.startsWith(".")
                || localPart.endsWith(".")
                || localPart.contains("..")) {
            return false;
        }

        String domain = value.substring(at + 1);
        if (domain.length() > 253) {
            return false;
        }

        String[] labels = domain.split("\\.", -1);
        if (labels.length < 2) {
            return false;
        }

        for (String label : labels) {
            if (label.isEmpty() || label.length() > 63
                    || !label.matches("[A-Za-z0-9](?:[A-Za-z0-9-]*[A-Za-z0-9])?")) {
                return false;
            }
        }

        return labels[labels.length - 1].length() >= 2;
    }

    public static boolean isValidPhone(String phone) {
        if (phone == null || phone.trim().length() > 20) {
            return false;
        }

        String value = PHONE_SEPARATORS.matcher(phone.trim()).replaceAll("");
        if (value.matches("[0-9]{9,10}")) {
            return true;
        }

        if (value.startsWith("+")) {
            return value.substring(1).matches("[0-9]{10,15}");
        }

        if (value.startsWith("00")) {
            return value.substring(2).matches("[0-9]{10,15}");
        }

        return false;
    }
}
