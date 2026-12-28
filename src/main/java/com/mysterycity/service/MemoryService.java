package com.mysterycity.service;

import com.mysterycity.util.GameResult;
import jakarta.enterprise.context.ApplicationScoped;

@ApplicationScoped
public class MemoryService {

    public static final int MIN_ATTEMPTS = 6;

    public static final int MIN_TIME = 5;
    public static final int MAX_TIME = 600;

    public static final int PERFECT_ATTEMPTS = 6; // 60 pts
    public static final int AVG_ATTEMPTS = 12; // 30 pts
    public static final int MAX_ATTEMPTS_FOR_SCORE = 18; // 0 pt au-delà

    public static final int FAST_TIME = 30; // 40 pts
    public static final int AVG_TIME = 60; // 20 pts
    public static final int SLOW_TIME = 120; // 0 pt au-delà

    // Évalue le score mémoire
    public GameResult evaluate(int attemptsCount, long timeSeconds, int pairsFound) {

        // Rejette résultat incohérent
        if (!isResultPlausible(attemptsCount, timeSeconds, pairsFound)) {
            GameResult rejected = new GameResult(0, false, 0);
            rejected.setMessage("Résultat incohérent — partie rejetée");
            return rejected;
        }

        // (2) Calcul du score d'efficacité (60 points max)
        int efficiencyScore = computeEfficiencyScore(attemptsCount);

        // (3) Calcul du score de temps (40 points max)
        int timeScore = computeTimeScore(timeSeconds);

        // Score borné à 100
        int totalScore = Math.min(efficiencyScore + timeScore, 100);

        // (5) Réussite: les 6 paires trouvées
        boolean success = pairsFound >= 6;

        GameResult r = new GameResult(totalScore, success, 0);
        r.setMessage(String.format(
            "Efficacité: %d/60 · Temps: %d/40 · Tentatives: %d · %ds",
            efficiencyScore, timeScore, attemptsCount, timeSeconds));
        return r;
    }

    // Vérifie score plausible
    private boolean isResultPlausible(int attemptsCount, long timeSeconds, int pairsFound) {
        if (pairsFound != 6) return false; // toutes les paires doivent être trouvées
        if (attemptsCount < MIN_ATTEMPTS) return false; // impossible d'avoir < 6 tentatives
        if (timeSeconds < MIN_TIME) return false; // trop rapide = suspect
        if (timeSeconds > MAX_TIME) return false; // trop lent = partie abandonnée
        return true;
    }

    // Score d'efficacité
    private int computeEfficiencyScore(int attemptsCount) {
        if (attemptsCount <= PERFECT_ATTEMPTS) return 60;
        if (attemptsCount >= MAX_ATTEMPTS_FOR_SCORE) return 0;
        // Score temps décroissant
        return (int) Math.round(60.0 * (MAX_ATTEMPTS_FOR_SCORE - attemptsCount)
                                / (MAX_ATTEMPTS_FOR_SCORE - PERFECT_ATTEMPTS));
    }

    // Score de temps
    private int computeTimeScore(long timeSeconds) {
        if (timeSeconds <= FAST_TIME) return 40;
        if (timeSeconds >= SLOW_TIME) return 0;
        return (int) Math.round(40.0 * (SLOW_TIME - timeSeconds)
                                / (SLOW_TIME - FAST_TIME));
    }
}

