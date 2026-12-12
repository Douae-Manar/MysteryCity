package com.mysterycity.service;

import com.mysterycity.util.GameResult;
import jakarta.enterprise.context.ApplicationScoped;

/**
 * ============================================================================
 * ArenaService — Logique métier de L'Arène chronométrée.
 * ============================================================================
 * Mini-jeu de réflexes et précision de 30 secondes dans le colisée céleste :
 *   - Boucliers dorés touchés : +7 points chacun
 *   - Cristaux d'azur touchés : +12 points chacun
 *   - Pièges rouges touchés   : -10 points chacun
 *   - Seuil de réussite       : 60 / 100
 *   - Récompense XP           : 120 XP à la première réussite (RG06)
 *
 * Sécurité (RG02, SC09) :
 *   Le jeu s'exécute côté navigateur (arena.js), mais le serveur contrôle la
 *   cohérence physique des métriques (30 s de partie) et recalcule le score
 *   final de manière autoritaire (on ne fait jamais confiance au score client).
 * ============================================================================
 */
@ApplicationScoped
public class ArenaService {

    /** Seuil minimum de réussite sur 100 */
    public static final int PASS_THRESHOLD = 60;

    /** Durée officielle de l'épreuve (en secondes) */
    public static final int OFFICIAL_DURATION = 30;

    /**
     * Évalue une partie de L'Arène chronométrée avec contrôle anti-triche.
     *
     * @param shieldsHit  nombre de boucliers dorés touchés
     * @param crystalsHit nombre de cristaux bleus touchés
     * @param trapsHit    nombre de pièges rouges touchés
     * @param timeSeconds durée effective de la session (attendue ~30 s)
     * @return GameResult contenant le score recalculé côté serveur (0..100)
     */
    public GameResult evaluate(int shieldsHit, int crystalsHit, int trapsHit, long timeSeconds) {
        if (!isResultPlausible(shieldsHit, crystalsHit, trapsHit, timeSeconds)) {
            GameResult rejected = new GameResult(0, false, 0);
            rejected.setMessage("Données d'arène incohérentes — tentative rejetée");
            return rejected;
        }

        int rawScore = (shieldsHit * 7) + (crystalsHit * 12) - (trapsHit * 10);
        int totalScore = Math.max(0, Math.min(100, rawScore));
        boolean success = totalScore >= PASS_THRESHOLD;

        GameResult result = new GameResult(totalScore, success, 0);
        result.setMessage(String.format(
                "Boucliers: %d · Cristaux: %d · Pièges: %d · %ds",
                shieldsHit, crystalsHit, trapsHit, timeSeconds));
        return result;
    }

    /**
     * Vérifie que les compteurs sont physiquement plausibles sur une partie de 30 s.
     */
    private boolean isResultPlausible(int shieldsHit, int crystalsHit, int trapsHit, long timeSeconds) {
        if (timeSeconds < 5 || timeSeconds > 60) return false;
        if (shieldsHit < 0 || crystalsHit < 0 || trapsHit < 0) return false;
        if (shieldsHit > 45 || crystalsHit > 25 || trapsHit > 30) return false;
        return (shieldsHit + crystalsHit) <= 55;
    }
}
