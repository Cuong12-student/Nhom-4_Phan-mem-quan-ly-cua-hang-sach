package qlchs.service;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * Băm mật khẩu nội bộ bằng PBKDF2-HMAC-SHA256.
 *
 * Dữ liệu cũ vẫn có thể đăng nhập một lần; sau lần đăng nhập thành công,
 * AdminDAO sẽ tự thay mật khẩu dạng chữ thường bằng chuỗi PBKDF2.
 */
public final class PasswordSecurityService {

    private static final String PREFIX = "PBKDF2";
    private static final int ITERATIONS = 120_000;
    private static final int SALT_BYTES = 16;
    private static final int HASH_BITS = 256;
    private static final SecureRandom RANDOM = new SecureRandom();

    private PasswordSecurityService() {
    }

    public static String hash(String rawPassword) {
        validateRawPassword(rawPassword);
        return encode(rawPassword);
    }

    public static String hashForMigration(String rawPassword) {
        if (rawPassword == null || rawPassword.isEmpty()) {
            throw new IllegalArgumentException(
                    "Mật khẩu cũ không hợp lệ.");
        }
        return encode(rawPassword);
    }

    private static String encode(String rawPassword) {
        byte[] salt = new byte[SALT_BYTES];
        RANDOM.nextBytes(salt);
        byte[] derived = derive(
                rawPassword.toCharArray(), salt, ITERATIONS);
        return PREFIX
                + "$" + ITERATIONS
                + "$" + Base64.getEncoder().encodeToString(salt)
                + "$" + Base64.getEncoder().encodeToString(derived);
    }

    public static boolean verify(
            String rawPassword,
            String storedPassword) {
        if (rawPassword == null || storedPassword == null) {
            return false;
        }
        if (!isEncoded(storedPassword)) {
            return MessageDigest.isEqual(
                    rawPassword.getBytes(StandardCharsets.UTF_8),
                    storedPassword.getBytes(StandardCharsets.UTF_8));
        }
        try {
            String[] parts = storedPassword.split("\\$", -1);
            if (parts.length != 4) return false;
            int iterations = Integer.parseInt(parts[1]);
            byte[] salt = Base64.getDecoder().decode(parts[2]);
            byte[] expected = Base64.getDecoder().decode(parts[3]);
            byte[] actual = derive(
                    rawPassword.toCharArray(), salt, iterations);
            return MessageDigest.isEqual(expected, actual);
        } catch (RuntimeException exception) {
            return false;
        }
    }

    public static boolean isEncoded(String storedPassword) {
        return storedPassword != null
                && storedPassword.startsWith(PREFIX + "$");
    }

    public static void validateRawPassword(String password) {
        if (password == null || password.length() < 8) {
            throw new IllegalArgumentException(
                    "Mật khẩu phải có ít nhất 8 ký tự.");
        }
        if (password.length() > 128) {
            throw new IllegalArgumentException(
                    "Mật khẩu không được vượt quá 128 ký tự.");
        }
        boolean hasLetter = false;
        boolean hasDigit = false;
        for (int index = 0; index < password.length(); index++) {
            char value = password.charAt(index);
            hasLetter |= Character.isLetter(value);
            hasDigit |= Character.isDigit(value);
        }
        if (!hasLetter || !hasDigit) {
            throw new IllegalArgumentException(
                    "Mật khẩu cần có cả chữ và số.");
        }
    }

    private static byte[] derive(
            char[] password,
            byte[] salt,
            int iterations) {
        PBEKeySpec spec = new PBEKeySpec(
                password, salt, iterations, HASH_BITS);
        try {
            SecretKeyFactory factory =
                    SecretKeyFactory.getInstance(
                            "PBKDF2WithHmacSHA256");
            return factory.generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException(
                    "Máy hiện tại không hỗ trợ PBKDF2-SHA256.",
                    exception);
        } finally {
            spec.clearPassword();
        }
    }
}
