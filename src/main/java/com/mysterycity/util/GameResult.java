package com.mysterycity.util;

import java.util.logging.Level;
import java.util.logging.Logger;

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

    // Retourne score
    public int getScore() { return score; }
    // Définit score
    public void setScore(int score) { this.score = score; }

    // Indique si succès
    public boolean isSuccess() { return success; }
    // Définit succès
    public void setSuccess(boolean success) { this.success = success; }

    // Retourne XP gagné
    public int getXpEarned() { return xpEarned; }
    // Définit XP gagné
    public void setXpEarned(int xpEarned) { this.xpEarned = xpEarned; }

    // Retourne message
    public String getMessage() { return message; }
    // Définit message
    public void setMessage(String message) { this.message = message; }

    // Logger simple
    protected static final Logger LOG = Logger.getLogger("com.mysterycity.service");

    // Journalise l'erreur
    protected static void logError(String context, Exception e) {
        LOG.log(Level.SEVERE, "Erreur dans " + context + " : " + e.getMessage(), e);
    }
}

