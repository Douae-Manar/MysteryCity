package com.mysterycity.dto;

// Soumission mémoire
public class MemorySubmission {
    private int attempts;
    private int timeSeconds;
    private int matchedPairs;

    // Retourne tentatives
    public int getAttempts() { return attempts; }
    // Définit tentatives
    public void setAttempts(int attempts) { this.attempts = attempts; }
    // Retourne temps secondes
    public int getTimeSeconds() { return timeSeconds; }
    // Définit temps secondes
    public void setTimeSeconds(int timeSeconds) { this.timeSeconds = timeSeconds; }
    // Retourne associé paires
    public int getMatchedPairs() { return matchedPairs; }
    // Définit associé paires
    public void setMatchedPairs(int matchedPairs) { this.matchedPairs = matchedPairs; }
}
