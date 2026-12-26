package com.mysterycity.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import java.time.LocalDateTime;

/**
 * Objet du catalogue « chasse aux objets cachés » (Laboratoire).
 * Chaque partie pioche NB_OBJETS objets au hasard parmi les actifs :
 * l'emoji est affiché sur la scène, le nom sert de label de trouvaille.
 * Géré par l'admin via /api/admin/objets-cache.
 */
@Entity
@Table(name = "objets_cache")
public class ObjetCacheItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Émoji affiché sur la scène (ex. 🧪). */
    @NotBlank
    @Column(nullable = false, length = 32)
    private String emoji;

    /** Nom de l'objet montré au joueur quand il est trouvé. */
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

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getEmoji() { return emoji; }
    public void setEmoji(String emoji) { this.emoji = emoji; }
    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
