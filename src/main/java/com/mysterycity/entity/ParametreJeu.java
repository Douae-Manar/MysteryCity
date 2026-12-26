package com.mysterycity.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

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

    // Définit valeur
    public void setValeur(Long valeur) {
        this.valeur = valeur;
        this.updatedAt = LocalDateTime.now();
    }

    // Getters et Setters
    public Long getId() { return id; }
    // Définit ID
    public void setId(Long id) { this.id = id; }
    // Retourne cle
    public String getCle() { return cle; }
    // Définit cle
    public void setCle(String cle) { this.cle = cle; }
    // Retourne valeur
    public Long getValeur() { return valeur; }
    // Retourne modifié à
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    // Définit modifié à
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}

