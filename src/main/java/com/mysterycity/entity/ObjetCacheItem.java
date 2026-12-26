package com.mysterycity.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import java.time.LocalDateTime;

@Entity
@Table(name = "objets_cache")
public class ObjetCacheItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @Column(nullable = false, length = 32)
    private String emoji;

    @NotBlank
    @Column(nullable = false, length = 100)
    private String nom;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public ObjetCacheItem() {}

    public ObjetCacheItem(String emoji, String nom) {
        this.emoji = emoji;
        this.nom = nom;
    }

    // Retourne ID
    public Long getId() { return id; }
    // Définit ID
    public void setId(Long id) { this.id = id; }
    // Retourne emoji
    public String getEmoji() { return emoji; }
    // Définit emoji
    public void setEmoji(String emoji) { this.emoji = emoji; }
    // Retourne nom
    public String getNom() { return nom; }
    // Définit nom
    public void setNom(String nom) { this.nom = nom; }
    // Retourne créé à
    public LocalDateTime getCreatedAt() { return createdAt; }
}
