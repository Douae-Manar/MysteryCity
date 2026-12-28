package com.mysterycity.security;

import com.mysterycity.dao.LoginThrottleDAO;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.Locale;
import java.util.concurrent.atomic.AtomicLong;

@ApplicationScoped
public class LoginThrottle {

    private static final int SEUIL_ECHECS = 5;
    private static final long FENETRE_MS = 10 * 60_000L;
    private static final long BLOCAGE_BASE_MS = 5 * 60_000L;
    private static final long BLOCAGE_MAX_MS = 60 * 60_000L;
    private static final long TTL_LIGNE_MS = 2 * 60 * 60_000L;
    private static final int PURGE_TOUS_LES_N = 256;

    @Inject private LoginThrottleDAO dao;

    private final AtomicLong compteurAppels = new AtomicLong();

    // Connexion bloquée
    public boolean estBloque(String ip, String compte) {
        purgerSiNecessaire();
        return estCleBloquee(cleIp(ip)) || estCleBloquee(cleCompte(compte));
    }

    // Secondes restantes
    public long secondesRestantes(String ip, String compte) {
        long resteIp = secondesCle(cleIp(ip));
        long resteCompte = secondesCle(cleCompte(compte));
        return Math.max(resteIp, resteCompte);
    }

    // Enregistre échec
    public void enregistrerEchec(String ip, String compte) {
        enregistrerSurCle(cleIp(ip));
        String cleC = cleCompte(compte);
        if (cleC != null) enregistrerSurCle(cleC);
    }

    // Réinitialise compteur
    public void reinitialiser(String ip, String compte) {
        reinitialiserCle(cleIp(ip));
        String cleC = cleCompte(compte);
        if (cleC != null) reinitialiserCle(cleC);
    }

    // Clés

    private static String cleIp(String ip) {
        return "ip:" + (ip == null ? "inconnu" : ip);
    }

    // Clé de compte
    private static String cleCompte(String compte) {
        if (compte == null) return null;
        String c = compte.trim().toLowerCase(Locale.ROOT);
        return c.isEmpty() ? null : "compte:" + c;
    }

    // Une ligne par clé

    private boolean estCleBloquee(String cle) {
        return dao.findByCle(cle)
                .map(e -> System.currentTimeMillis() < e.getBloqueJusqu())
                .orElse(false);
    }

    // Secondes de la clé
    private long secondesCle(String cle) {
        if (cle == null) return 0;
        return dao.findByCle(cle)
                .map(e -> Math.max(0, (e.getBloqueJusqu() - System.currentTimeMillis()) / 1000))
                .orElse(0L);
    }

    // Enregistre sur clé
    private void enregistrerSurCle(String cle) {
        if (cle == null) return;
        dao.incrementerEchec(cle, System.currentTimeMillis(),
                SEUIL_ECHECS, FENETRE_MS, BLOCAGE_BASE_MS, BLOCAGE_MAX_MS);
    }

    // Réinitialise clé
    private void reinitialiserCle(String cle) {
        if (cle == null) return;
        dao.findByCle(cle).ifPresent(dao::delete);
    }

    // Purge si nécessaire
    private void purgerSiNecessaire() {
        if (compteurAppels.incrementAndGet() % PURGE_TOUS_LES_N != 0) return;
        try {
            dao.supprimerObsoletes(System.currentTimeMillis() - TTL_LIGNE_MS);
        } catch (RuntimeException ignore) {
            // Purge best-effort
        }
    }
}

