package com.mysterycity.util;

import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * ============================================================================
 * GameResult — DTO simple transportant le résultat d'une partie.
 * ============================================================================
 * Renvoyé par les services de jeu (QuizService, LogicService, MemoryService)
 * vers les Servlets. Regroupe :
 *   - le score sur 100
 *   - la réussite (true/false selon le seuil du défi)
 *   - les XP gagnés (0 si déjà réussi avant, RG06)
 *   - le détail des réponses (pour attempt_answers)
 *
 * On utilise un DTO plutôt que de faire persister directement dans le service
 * pour découpler la logique de calcul de la persistance (bonne pratique MVC).
 * ============================================================================
 */
public class GameResult {

    private int score;
    private boolean success;
    private int xpEarned;
    private String message;

    public GameResult() { }

    public GameResult(int score, boolean success, int xpEarned) {
        this.score = score;
        this.success = success;
        this.xpEarned = xpEarned;
    }

    public int getScore() { return score; }
    public void setScore(int score) { this.score = score; }

    public boolean isSuccess() { return success; }
    public void setSuccess(boolean success) { this.success = success; }

    public int getXpEarned() { return xpEarned; }
    public void setXpEarned(int xpEarned) { this.xpEarned = xpEarned; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }

    // Logger simple — utilisé par les services pour tracer les erreurs
    protected static final Logger LOG = Logger.getLogger("com.mysterycity.service");

    /** Logge une erreur avec un contexte (sans exposer la stack trace au client). */
    protected static void logError(String context, Exception e) {
        LOG.log(Level.SEVERE, "Erreur dans " + context + " : " + e.getMessage(), e);
    }
}
