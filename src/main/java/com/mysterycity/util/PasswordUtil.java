package com.mysterycity.util;

import jakarta.enterprise.context.ApplicationScoped;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.NoSuchAlgorithmException;
import java.security.spec.InvalidKeySpecException;
import java.util.HexFormat;
import java.util.Objects;

/**
 * ============================================================================
 * PasswordUtil — Hachage et vérification des mots de passe (PBKDF2).
 * ============================================================================
 * Référence cahier des charges §8 (Sécurité) :
 *   « Mots de passe hachés (PBKDF2 ou BCrypt) ; [...] le mot de passe n'est
 *     jamais stocké en clair (RG11). »
 *
 * Format stocké en base (colonne users.password_hash) :
 *   iterations:saltHex:hashHex
 *   Exemple : 65536:5bd055b8c2d2898cd45b0e49ba99e1a3:64edf5b39779e3aec7d5...
 *
 * Pourquoi PBKDF2 plutôt qu'un simple SHA-256 ?
 *   - SHA-256 est TROP rapide : un attaquant peut tester des millions de
 *     mots de passe par seconde.
 *   - PBKDF2 applique un grand nombre d'itérations (65536 ici) du HMAC-SHA256
 *     pour ralentir volontairement le calcul.
 *   - Chaque utilisateur a son propre sel aléatoire (16 octets), donc deux
 *     comptes avec le même mot de passe auront des hashes différents.
 *
 * CDI : @ApplicationScoped car la classe n'a pas d'état (stateless).
 *
 * Remarque : ce utilitaire est PRINCIPALEMENT utilisé par le Membre 1
 * (AuthService), mais il est documenté ici pour fixer le format de hash
 * utilisé dans data.sql.
 * ============================================================================
 */
@ApplicationScoped
public class PasswordUtil {

    /** Nombre d'itérations PBKDF2 — plus c'est élevé, plus c'est lent (et sûr). */
    private static final int ITERATIONS = 65536;

    /** Longueur de la clé dérivée (256 bits = 32 octets). */
    private static final int KEY_LENGTH = 32;  // 256 bits

    /** Longueur du sel (16 octets = 128 bits). */
    private static final int SALT_LENGTH = 16;

    /**
     * Hash factice au format valide utilisé quand l'identifiant est inconnu :
     * le verify() coûte le même temps PBKDF2 → pas d'énumération par timing.
     */
    public static final String HASH_BOUCHON =
            "65536:00000000000000000000000000000000"
            + ":0000000000000000000000000000000000000000000000000000000000000000";

    /**
     * Hache un mot de passe en clair et renvoie la chaîne à stocker en base.
     *
     * @param plainPassword mot de passe en clair (jamais stocké)
     * @return "iterations:saltHex:hashHex"
     */
    public String hash(String plainPassword) {
        Objects.requireNonNull(plainPassword, "Mot de passe null");
        byte[] salt = new byte[SALT_LENGTH];
        new java.security.SecureRandom().nextBytes(salt);
        byte[] hash = pbkdf2(plainPassword.toCharArray(), salt, ITERATIONS, KEY_LENGTH);
        return ITERATIONS + ":" + toHex(salt) + ":" + toHex(hash);
    }

    /**
     * Vérifie qu'un mot de passe en clair correspond à un hash stocké.
     * Utilisé par AuthService.login.
     *
     * @param plainPassword mot de passe saisi par l'utilisateur
     * @param stored        hash stocké en base ("iter:saltHex:hashHex")
     * @return true si le mot de passe est correct
     */
    public boolean verify(String plainPassword, String stored) {
        if (plainPassword == null || stored == null) return false;
        String[] parts = stored.split(":");
        if (parts.length != 3) return false;

        try {
            int iterations = Integer.parseInt(parts[0]);
            byte[] salt = fromHex(parts[1]);
            byte[] expectedHash = fromHex(parts[2]);
            byte[] actualHash = pbkdf2(plainPassword.toCharArray(), salt, iterations, expectedHash.length);

            // Comparaison en temps constant pour éviter les attaques par timing
            return slowEquals(expectedHash, actualHash);
        } catch (NumberFormatException e) {
            return false;
        }
    }

    // ------------------------------------------------------------------
    // Internes
    // ------------------------------------------------------------------

    /** Calcule le hash PBKDF2-HMAC-SHA256. */
    private byte[] pbkdf2(char[] password, byte[] salt, int iterations, int keyLength) {
        PBEKeySpec spec = new PBEKeySpec(password, salt, iterations, keyLength * 8);
        try {
            SecretKeyFactory factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            return factory.generateSecret(spec).getEncoded();
        } catch (NoSuchAlgorithmException | InvalidKeySpecException e) {
            // Ne JAMAIS exposer l'exception au client : convertir en RuntimeException
            throw new IllegalStateException("PBKDF2 indisponible (JDK corrompu?)", e);
        } finally {
            spec.clearPassword();
        }
    }

    /** Comparaison en temps constant (anti timing-attack). */
    private boolean slowEquals(byte[] a, byte[] b) {
        int diff = a.length ^ b.length;
        for (int i = 0; i < a.length && i < b.length; i++) {
            diff |= a[i] ^ b[i];
        }
        return diff == 0;
    }

    /** byte[] -> String hexadécimal minuscule */
    private String toHex(byte[] bytes) {
        return HexFormat.of().formatHex(bytes);
    }

    /** String hexadécimal -> byte[] */
    private byte[] fromHex(String hex) {
        return HexFormat.of().parseHex(hex);
    }
}
