package com.mysterycity.service;

import com.mysterycity.util.GameResult;
import jakarta.enterprise.context.ApplicationScoped;

/**
 * ============================================================================
 * MemoryService — Logique métier du Memory (Forêt mystérieuse) — BF07.
 * ============================================================================
 * Référence cahier des charges §6.3 :
 *   - Grille 12 cartes / 6 paires (côté navigateur : memory.js)
 *   - Score sur 100 = 60 points d'efficacité + 40 points de temps
 *   - Réussite : retrouver les 6 paires (quel que soit le score)
 *   - Récompense : 70 XP à la première réussite
 *
 * SPÉCIFICITÉ :
 *   Contrairement au quiz/logic, le Memory se joue entièrement côté navigateur
 *   (JavaScript). Le serveur ne fait QUE contrôler la cohérence du résultat
 *   envoyé par le client (SC09).
 *
 * Contrôle serveur (cahier des charges §6.3, SC09) :
 *   - au moins 6 tentatives (minimum théorique pour 6 paires)
 *   - temps plausible (entre 5 et 600 secondes — un joueur honnête met
 *     au moins quelques secondes, et moins de 10 minutes)
 *   - si le résultat est incohérent, on rejette (score = 0, success = false)
 *
 * Formule du score :
 *   - Efficacité (60 points) : moins de tentatives = plus de points
 *     * 6 tentatives  = 60 (parfait)
 *     * 12 tentatives = 30 (moyen)
 *     * 18+ tentatives = 0
 *   - Temps (40 points) : plus rapide = plus de points
 *     * <= 30s = 40
 *     * 60s    = 20
 *     * >= 120s = 0
 * ============================================================================
 */
@ApplicationScoped
public class MemoryService {

    /** Seuil minimum de tentatives pour qu'une partie soit valide */
    public static final int MIN_ATTEMPTS = 6;

    /** Bornes de temps plausible (en secondes) pour rejeter la triche */
    public static final int MIN_TIME = 5;
    public static final int MAX_TIME = 600;

    /** Bornes de tentatives pour le score d'efficacité */
    public static final int PERFECT_ATTEMPTS = 6;   // 60 pts
    public static final int AVG_ATTEMPTS     = 12;  // 30 pts
    public static final int MAX_ATTEMPTS_FOR_SCORE = 18; // 0 pt au-delà

    /** Bornes de temps pour le score de rapidité (en secondes) */
    public static final int FAST_TIME = 30;   // 40 pts
    public static final int AVG_TIME  = 60;   // 20 pts
    public static final int SLOW_TIME = 120;  // 0 pt au-delà

    /**
     * Évalue le résultat envoyé par le navigateur (memory.js).
     *
     * @param attemptsCount nombre de tentatives (paires retournées, pas
     *                      le nombre de clics)
     * @param timeSeconds   temps total de la partie en secondes
     * @param pairsFound    nombre de paires trouvées (doit être 6 pour réussir)
     * @return GameResult (score sur 100, success, xpEarned=0 — XP gérés ailleurs)
     */
    public GameResult evaluate(int attemptsCount, long timeSeconds, int pairsFound) {

        // (1) Contrôle de cohérence (SC09) : un résultat incohérent est rejeté
        if (!isResultPlausible(attemptsCount, timeSeconds, pairsFound)) {
            GameResult rejected = new GameResult(0, false, 0);
            rejected.setMessage("Résultat incohérent — partie rejetée");
            return rejected;
        }

        // (2) Calcul du score d'efficacité (60 points max)
        int efficiencyScore = computeEfficiencyScore(attemptsCount);

        // (3) Calcul du score de temps (40 points max)
        int timeScore = computeTimeScore(timeSeconds);

        // (4) Score total = somme (borné à 100 par sécurité)
        int totalScore = Math.min(efficiencyScore + timeScore, 100);

        // (5) Réussite : les 6 paires trouvées
        boolean success = pairsFound >= 6;

        GameResult r = new GameResult(totalScore, success, 0);
        r.setMessage(String.format(
            "Efficacité: %d/60 · Temps: %d/40 · Tentatives: %d · %ds",
            efficiencyScore, timeScore, attemptsCount, timeSeconds));
        return r;
    }

    /**
     * Vérifie la cohérence du résultat envoyé par le navigateur (SC09).
     * Un joueur honnête a au minimum 6 tentatives (une par paire) et met
     * entre quelques secondes et 10 minutes.
     */
    private boolean isResultPlausible(int attemptsCount, long timeSeconds, int pairsFound) {
        if (pairsFound != 6) return false;       // toutes les paires doivent être trouvées
        if (attemptsCount < MIN_ATTEMPTS) return false;  // impossible d'avoir < 6 tentatives
        if (timeSeconds < MIN_TIME) return false;       // trop rapide = suspect
        if (timeSeconds > MAX_TIME) return false;       // trop lent = partie abandonnée
        return true;
    }

    /**
     * Score d'efficacité (60 points max).
     *   - 6 tentatives  => 60 pts (parfait, une seule par paire)
     *   - 12 tentatives => 30 pts (moyen)
     *   - 18+ tentatives => 0 pt
     * Formule : interpolation linéaire entre PERFECT (60) et MAX (0).
     */
    private int computeEfficiencyScore(int attemptsCount) {
        if (attemptsCount <= PERFECT_ATTEMPTS) return 60;
        if (attemptsCount >= MAX_ATTEMPTS_FOR_SCORE) return 0;
        // interpolation linéaire décroissante entre 6 (60 pts) et 18 (0 pt)
        return (int) Math.round(60.0 * (MAX_ATTEMPTS_FOR_SCORE - attemptsCount)
                                / (MAX_ATTEMPTS_FOR_SCORE - PERFECT_ATTEMPTS));
    }

    /**
     * Score de temps (40 points max).
     *   - <= 30s => 40 pts (très rapide)
     *   - 60s    => 20 pts
     *   - >= 120s => 0 pt
     */
    private int computeTimeScore(long timeSeconds) {
        if (timeSeconds <= FAST_TIME) return 40;
        if (timeSeconds >= SLOW_TIME) return 0;
        return (int) Math.round(40.0 * (SLOW_TIME - timeSeconds)
                                / (SLOW_TIME - FAST_TIME));
    }
}
