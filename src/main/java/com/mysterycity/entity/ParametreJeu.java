package com.mysterycity.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * Paramètre de jeu modifiable par l'admin (durées de phases, XP, seuils).
 * Une ligne par clé ; les valeurs par défaut sont définies dans ReglesJeuService.
 */
@Entity
@Table(name = "parametres_jeu", uniqueConstraints = @UniqueConstraint(columnNames = "cle"))
public class ParametreJeu {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 80, unique = true)
    private String cle;

    @Column(nullable = false)
    private Long valeur;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    public ParametreJeu() {}

    public ParametreJeu(String cle, Long valeur) {
        this.cle = cle;
        this.valeur = valeur;
        this.updatedAt = LocalDateTime.now();
    }

    public void setValeur(Long valeur) {
        this.valeur = valeur;
        this.updatedAt = LocalDateTime.now();
    }

    // Getters et Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getCle() { return cle; }
    public void setCle(String cle) { this.cle = cle; }
    public Long getValeur() { return valeur; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
