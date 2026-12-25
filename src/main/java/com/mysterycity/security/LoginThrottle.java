package com.mysterycity.security;

import com.mysterycity.dao.LoginThrottleDAO;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.Locale;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Anti brute-force des endpoints de connexion (servlet /login et REST
 * /api/auth/login). Compte les échecs par DEUX clés :
 *   - "ip:<adresse>"   → bloque une IP qui frappe fort ;
 *   - "compte:<identifiant>" → bloque un compte ciblé même depuis
 *     plusieurs IP (botnet / credentials stuffing).
 * Une clé bloquée par l'une OU l'autre des deux bloque la tentative.
 *
 * Persistance en base (table login_throttle) : les compteurs sont
 * partagés entre nœuds WildFly — pas de limite mono-instance comme
 * le serait une table ConcurrentHashMap. Une purge opportuniste
 * supprime les lignes inactives depuis plus de 2 h.
 */
@ApplicationScoped
public class LoginThrottle {

    /** Échecs tolérés dans la fenêtre avant blocage. */
    private static final int SEUIL_ECHECS = 5;
    /** Fenêtre de comptage des échecs (10 min). */
    private static final long FENETRE_MS = 10 * 60_000L;
    /** Blocage initial (5 min), doublé à chaque nouveau seuil, plafonné à 1 h. */
    private static final long BLOCAGE_BASE_MS = 5 * 60_000L;
    private static final long BLOCAGE_MAX_MS = 60 * 60_000L;
    /** Une ligne sans mise à jour depuis 2 h est purgeable (> blocage max). */
    private static final long TTL_LIGNE_MS = 2 * 60 * 60_000L;
    /** Purge de la table tous les N appels (évite un DELETE à chaque requête). */
    private static final int PURGE_TOUS_LES_N = 256;

    @Inject private LoginThrottleDAO dao;

    private final AtomicLong compteurAppels = new AtomicLong();

    /**
     * @return true si la connexion depuis `ip` pour `compte` est bloquée
     *         (l'un des deux seuils suffit).
     */
    public boolean estBloque(String ip, String compte) {
        purgerSiNecessaire();
        return estCleBloquee(cleIp(ip)) || estCleBloquee(cleCompte(compte));
    }

    /** Temps restant de blocage en secondes (0 si non bloqué) — max des deux clés. */
    public long secondesRestantes(String ip, String compte) {
        long resteIp = secondesCle(cleIp(ip));
        long resteCompte = secondesCle(cleCompte(compte));
        return Math.max(resteIp, resteCompte);
    }

    /** Enregistre un échec de connexion pour l'IP et le compte. */
    public void enregistrerEchec(String ip, String compte) {
        enregistrerSurCle(cleIp(ip));
        String cleC = cleCompte(compte);
        if (cleC != null) enregistrerSurCle(cleC);
    }

    /** Connexion réussie : on oublie les échecs de l'IP et du compte. */
    public void reinitialiser(String ip, String compte) {
        reinitialiserCle(cleIp(ip));
        String cleC = cleCompte(compte);
        if (cleC != null) reinitialiserCle(cleC);
    }

    // ======================================================================
    // Clés
    // ======================================================================

    private static String cleIp(String ip) {
        return "ip:" + (ip == null ? "inconnu" : ip);
    }

    /** Clé compte normalisée, ou null si identifiant absent/vide. */
    private static String cleCompte(String compte) {
        if (compte == null) return null;
        String c = compte.trim().toLowerCase(Locale.ROOT);
        return c.isEmpty() ? null : "compte:" + c;
    }

    // ======================================================================
    // Opérations par clé (une ligne login_throttle chacune)
    // ======================================================================

    private boolean estCleBloquee(String cle) {
        return dao.findByCle(cle)
                .map(e -> System.currentTimeMillis() < e.getBloqueJusqu())
                .orElse(false);
    }

    private long secondesCle(String cle) {
        if (cle == null) return 0;
        return dao.findByCle(cle)
                .map(e -> Math.max(0, (e.getBloqueJusqu() - System.currentTimeMillis()) / 1000))
                .orElse(0L);
    }

    /** Enregistre un échec sur une clé — atomique, tx indépendante (REQUIRES_NEW). */
    private void enregistrerSurCle(String cle) {
        if (cle == null) return;
        dao.incrementerEchec(cle, System.currentTimeMillis(),
                SEUIL_ECHECS, FENETRE_MS, BLOCAGE_BASE_MS, BLOCAGE_MAX_MS);
    }

    private void reinitialiserCle(String cle) {
        if (cle == null) return;
        dao.findByCle(cle).ifPresent(dao::delete);
    }

    /** Purge périodique des lignes mortes (toutes les 256 requêtes). */
    private void purgerSiNecessaire() {
        if (compteurAppels.incrementAndGet() % PURGE_TOUS_LES_N != 0) return;
        try {
            dao.supprimerObsoletes(System.currentTimeMillis() - TTL_LIGNE_MS);
        } catch (RuntimeException ignore) {
            // La purge est best-effort : un échec ne doit jamais bloquer un login.
        }
    }
}
