package com.mysterycity.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "deblocage_admin",
        uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "game"}))
public class DeblocageAdmin {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false, length = 30)
    private String game;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public DeblocageAdmin() {
    }

    public DeblocageAdmin(User user, String game) {
        this.user = user;
        this.game = game;
    }

    // Retourne ID
    public Long getId() {
        return id;
    }

    // Définit ID
    public void setId(Long id) {
        this.id = id;
    }

    // Retourne utilisateur
    public User getUser() {
        return user;
    }

    // Définit utilisateur
    public void setUser(User user) {
        this.user = user;
    }

    // Retourne jeu
    public String getGame() {
        return game;
    }

    // Définit jeu
    public void setGame(String game) {
        this.game = game;
    }

    // Retourne créé à
    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
