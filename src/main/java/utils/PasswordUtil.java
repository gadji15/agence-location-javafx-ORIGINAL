package utils;

import org.mindrot.jbcrypt.BCrypt;

import java.util.regex.Pattern;

public final class PasswordUtil {
    private static final Pattern BCRYPT_HASH =
            Pattern.compile("^\\$2a\\$(0[4-9]|[12][0-9]|3[01])\\$[./A-Za-z0-9]{53}$");

    private PasswordUtil() {}

    public static String hash(String password) {
        if (password == null) {
            throw new IllegalArgumentException("password must not be null");
        }
        return BCrypt.hashpw(password, BCrypt.gensalt(10));
    }

    public static boolean matches(String password, String storedPassword) {
        if (password == null || storedPassword == null) {
            return false;
        }
        if (!isBcryptHash(storedPassword)) {
            return !storedPassword.startsWith("$2") && storedPassword.equals(password);
        }
        try {
            return BCrypt.checkpw(password, storedPassword);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    public static boolean isBcryptHash(String value) {
        return value != null && BCRYPT_HASH.matcher(value).matches();
    }

    public static boolean needsRehash(String value) {
        return value != null && !isBcryptHash(value);
    }
}
