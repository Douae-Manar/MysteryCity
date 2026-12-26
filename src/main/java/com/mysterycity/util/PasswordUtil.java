package com.mysterycity.util;

import jakarta.enterprise.context.ApplicationScoped;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.NoSuchAlgorithmException;
import java.security.spec.InvalidKeySpecException;
import java.util.HexFormat;
import java.util.Objects;

@ApplicationScoped
public class PasswordUtil {

    private static final int ITERATIONS = 65536;

    private static final int KEY_LENGTH = 32; // 256 bits

    private static final int SALT_LENGTH = 16;

    public static final String HASH_BOUCHON =
            "65536:00000000000000000000000000000000"
            + ":0000000000000000000000000000000000000000000000000000000000000000";

    // Hache le mot de passe
    public String hash(String plainPassword) {
        Objects.requireNonNull(plainPassword, "Mot de passe null");
        byte[] salt = new byte[SALT_LENGTH];
        new java.security.SecureRandom().nextBytes(salt);
        byte[] hash = pbkdf2(plainPassword.toCharArray(), salt, ITERATIONS, KEY_LENGTH);
        return ITERATIONS + ":" + toHex(salt) + ":" + toHex(hash);
    }

    // Vérifie le mot de passe
    public boolean verify(String plainPassword, String stored) {
        if (plainPassword == null || stored == null) return false;
        String[] parts = stored.split(":");
        if (parts.length != 3) return false;

        try {
            int iterations = Integer.parseInt(parts[0]);
            byte[] salt = fromHex(parts[1]);
            byte[] expectedHash = fromHex(parts[2]);
            byte[] actualHash = pbkdf2(plainPassword.toCharArray(), salt, iterations, expectedHash.length);

            // Comparaison temps constant
            return slowEquals(expectedHash, actualHash);
        } catch (NumberFormatException e) {
            return false;
        }
    }

    // Internes

    private byte[] pbkdf2(char[] password, byte[] salt, int iterations, int keyLength) {
        PBEKeySpec spec = new PBEKeySpec(password, salt, iterations, keyLength * 8);
        try {
            SecretKeyFactory factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            return factory.generateSecret(spec).getEncoded();
        } catch (NoSuchAlgorithmException | InvalidKeySpecException e) {
            // Jamais d'exception exposée
            throw new IllegalStateException("PBKDF2 indisponible (JDK corrompu?)", e);
        } finally {
            spec.clearPassword();
        }
    }

    // Comparaison temps constant
    private boolean slowEquals(byte[] a, byte[] b) {
        int diff = a.length ^ b.length;
        for (int i = 0; i < a.length && i < b.length; i++) {
            diff |= a[i] ^ b[i];
        }
        return diff == 0;
    }

    // Convertit en hexadécimal
    private String toHex(byte[] bytes) {
        return HexFormat.of().formatHex(bytes);
    }

    // Convertit depuis hexadécimal
    private byte[] fromHex(String hex) {
        return HexFormat.of().parseHex(hex);
    }
}

