package com.mysterycity.dto;

/**
 * DTO pour la soumission du résultat Memory.
 */
public class MemorySubmission {
    private int attempts;
    private int timeSeconds;

    public int getAttempts() { return attempts; }
    public void setAttempts(int attempts) { this.attempts = attempts; }
    public int getTimeSeconds() { return timeSeconds; }
    public void setTimeSeconds(int timeSeconds) { this.timeSeconds = timeSeconds; }
}
