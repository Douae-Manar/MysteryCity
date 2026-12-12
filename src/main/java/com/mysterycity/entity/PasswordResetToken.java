package com.mysterycity.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * Jeton de réinitialisation de mot de passe (comptes locaux uniquement).
 * Seul le hash SHA-256 du jeton est stocké : une fuite de BDD ne permet
 * pas de rejouer les liens. Usage unique, expire après 30 minutes.
 */
@Entity
@Table(name = "password_reset_tokens")
public class PasswordResetToken {

    public static final int DUREE_VALIDITE_MINUTES = 30;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    /** Hash SHA-256 du jeton envoyé par email — jamais le jeton en clair. */
    @Column(nullable = false, length = 64)
    private String tokenHash;

    @Column(nullable = false)
    private LocalDateTime expiresAt;

    @Column(nullable = false)
    private Boolean used = false;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public PasswordResetToken() {}

    public PasswordResetToken(User user, String tokenHash) {
        this.user = user;
        this.tokenHash = tokenHash;
        this.expiresAt = LocalDateTime.now()
                .plusMinutes(DUREE_VALIDITE_MINUTES);
    }

    /** Vrai si le jeton est encore utilisable (non utilisé, non expiré). */
    public boolean estValide() {
        return !Boolean.TRUE.equals(used) && LocalDateTime.now().isBefore(expiresAt);
    }

    // Getters et Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public String getTokenHash() { return tokenHash; }
    public void setTokenHash(String tokenHash) { this.tokenHash = tokenHash; }
    public LocalDateTime getExpiresAt() { return expiresAt; }
    public void setExpiresAt(LocalDateTime expiresAt) { this.expiresAt = expiresAt; }
    public Boolean getUsed() { return used; }
    public void setUsed(Boolean used) { this.used = used; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
