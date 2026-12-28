package com.mysterycity.service;

import com.mysterycity.util.GameResult;
import jakarta.enterprise.context.ApplicationScoped;

@ApplicationScoped
public class ArenaService {

    public static final int PASS_THRESHOLD = 60;

    public static final int OFFICIAL_DURATION = 30;

    // Évalue le score arène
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

    // Vérifie score plausible
    public boolean isResultPlausible(int shieldsHit, int crystalsHit, int trapsHit, long timeSeconds) {
        if (timeSeconds < 5 || timeSeconds > 60) return false;
        if (shieldsHit < 0 || crystalsHit < 0 || trapsHit < 0) return false;
        if (shieldsHit > 45 || crystalsHit > 25 || trapsHit > 30) return false;
        return (shieldsHit + crystalsHit) <= 55;
    }
}
