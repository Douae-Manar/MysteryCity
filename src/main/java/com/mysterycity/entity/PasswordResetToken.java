package com.mysterycity.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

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

    // Jeton valide
    public boolean estValide() {
        return !Boolean.TRUE.equals(used) && LocalDateTime.now().isBefore(expiresAt);
    }

    // Getters et Setters
    public Long getId() { return id; }
    // Définit ID
    public void setId(Long id) { this.id = id; }
    // Retourne utilisateur
    public User getUser() { return user; }
    // Définit utilisateur
    public void setUser(User user) { this.user = user; }
    // Retourne jeton hachage
    public String getTokenHash() { return tokenHash; }
    // Définit jeton hachage
    public void setTokenHash(String tokenHash) { this.tokenHash = tokenHash; }
    // Retourne expire à
    public LocalDateTime getExpiresAt() { return expiresAt; }
    // Définit expire à
    public void setExpiresAt(LocalDateTime expiresAt) { this.expiresAt = expiresAt; }
    // Retourne utilisé
    public Boolean getUsed() { return used; }
    // Définit utilisé
    public void setUsed(Boolean used) { this.used = used; }
    // Retourne créé à
    public LocalDateTime getCreatedAt() { return createdAt; }
}

