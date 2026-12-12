package com.mysterycity.security;

import jakarta.enterprise.context.ApplicationScoped;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Anti brute-force des endpoints de connexion (servlet /login et REST
 * /api/auth/login). Compte les échecs par adresse IP : passé le seuil,
 * les tentatives sont bloquées pendant une durée croissante.
 * En mémoire (mono-instance) — suffisant pour le déploiement WildFly simple.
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

    private record Compteur(long debut, int echecs, long bloquéJusqu, int paliers) { }

    private final Map<String, Compteur> compteurs = new ConcurrentHashMap<>();

    /**
     * @return true si l'IP est actuellement bloquée (trop d'échecs récents).
     */
    public boolean estBloque(String cle) {
        Compteur c = compteurs.get(cle);
        return c != null && System.currentTimeMillis() < c.bloquéJusqu();
    }

    /** Temps restant de blocage en secondes (0 si non bloqué). */
    public long secondesRestantes(String cle) {
        Compteur c = compteurs.get(cle);
        if (c == null) return 0;
        return Math.max(0, (c.bloquéJusqu() - System.currentTimeMillis()) / 1000);
    }

    /** Enregistre un échec de connexion pour cette IP. */
    public void enregistrerEchec(String cle) {
        long maintenant = System.currentTimeMillis();
        compteurs.compute(cle, (k, c) -> {
            if (c == null || maintenant - c.debut() > FENETRE_MS) {
                c = new Compteur(maintenant, 0, 0, 0);
            }
            int echecs = c.echecs() + 1;
            long bloqueJusqu = c.bloquéJusqu();
            int paliers = c.paliers();
            if (echecs >= SEUIL_ECHECS * (paliers + 1)) {
                // Nouveau palier franchi : blocage de plus en plus long
                paliers++;
                bloqueJusqu = maintenant + Math.min(BLOCAGE_BASE_MS << Math.min(paliers - 1, 4),
                        BLOCAGE_MAX_MS);
            }
            return new Compteur(c.debut(), echecs, bloqueJusqu, paliers);
        });
    }

    /** Connexion réussie : on oublie les échecs de cette IP. */
    public void reinitialiser(String cle) {
        compteurs.remove(cle);
    }
}
