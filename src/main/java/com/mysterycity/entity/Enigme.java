package com.mysterycity.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import java.time.LocalDateTime;

@Entity
@Table(name = "enigmes")
public class Enigme {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "Le titre est obligatoire")
    @Column(nullable = false, length = 200)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @NotBlank(message = "La solution est obligatoire")
    @Column(nullable = false, columnDefinition = "TEXT")
    private String solution;

    // Indice partagé partiellement
    @Column(name = "clue_text", columnDefinition = "TEXT")
    private String clueText;

    @Column(nullable = false)
    private Boolean active = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    public Enigme() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    // Définit actifs
    public void setActive(Boolean active) {
        this.active = active;
        this.updatedAt = LocalDateTime.now();
    }

    // Getters et Setters
    public Long getId() { return id; }
    // Définit ID
    public void setId(Long id) { this.id = id; }
    // Retourne titre
    public String getTitle() { return title; }
    // Définit titre
    public void setTitle(String title) { this.title = title; }
    // Retourne description
    public String getDescription() { return description; }
    // Définit description
    public void setDescription(String description) { this.description = description; }
    // Retourne solution
    public String getSolution() { return solution; }
    // Définit solution
    public void setSolution(String solution) { this.solution = solution; }
    // Retourne indice texte
    public String getClueText() { return clueText; }
    // Définit indice texte
    public void setClueText(String clueText) { this.clueText = clueText; }
    // Retourne actifs
    public Boolean getActive() { return active; }
    // Retourne créé à
    public LocalDateTime getCreatedAt() { return createdAt; }
    // Définit créé à
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    // Retourne modifié à
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    // Définit modifié à
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}

