package com.mysterycity.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * Blocage manuel posé par un administrateur sur un jeu/zône pour un joueur.
 * Le blocage prime sur la progression et sur les déblocages admin :
 * la zone apparaît LOCKED dans la ville et ne peut pas être lancée.
 * La clé `game` utilise les noms de zones : BIBLIOTHEQUE, FORET,
 * LABORATOIRE, ARENE, TRAITOR, ESCAPE_ROOM.
 */
@Entity
@Table(name = "blocage_admin",
        uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "game"}))
public class BlocageAdmin {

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

    public BlocageAdmin() {
    }

    public BlocageAdmin(User user, String game) {
        this.user = user;
        this.game = game;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public String getGame() {
        return game;
    }

    public void setGame(String game) {
        this.game = game;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
