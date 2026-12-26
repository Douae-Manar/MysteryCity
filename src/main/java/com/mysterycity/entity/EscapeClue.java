package com.mysterycity.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import java.time.LocalDateTime;

@Entity
@Table(name = "escape_clues")
@NamedQueries({
    @NamedQuery(name = "EscapeClue.findAll", query = "SELECT ec FROM EscapeClue ec"),
    @NamedQuery(name = "EscapeClue.findById", query = "SELECT ec FROM EscapeClue ec WHERE ec.id = :id"),
    @NamedQuery(name = "EscapeClue.findByPuzzle", query = "SELECT ec FROM EscapeClue ec WHERE ec.escapePuzzle.id = :puzzleId"),
    @NamedQuery(name = "EscapeClue.findByPuzzleAndPlayer", query = "SELECT ec FROM EscapeClue ec WHERE ec.escapePuzzle.id = :puzzleId AND ec.player.id = :playerId"),
    @NamedQuery(name = "EscapeClue.findByPlayer", query = "SELECT ec FROM EscapeClue ec WHERE ec.player.id = :playerId")
})
public class EscapeClue {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "puzzle_id", nullable = false)
    private EscapePuzzle escapePuzzle;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "player_id", nullable = false)
    private User player;

    @NotBlank(message = "Le texte de l'indice est obligatoire")
    @Column(nullable = false, columnDefinition = "TEXT")
    private String clueText;

    @Column(nullable = false)
    private Integer clueOrder = 0;

    @Column(nullable = false)
    private Boolean isRevealed = false;

    @Column(name = "revealed_at")
    private LocalDateTime revealedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    // Constructeurs
    public EscapeClue() {
        this.createdAt = LocalDateTime.now();
    }

    public EscapeClue(EscapePuzzle escapePuzzle, User player, String clueText) {
        this();
        this.escapePuzzle = escapePuzzle;
        this.player = player;
        this.clueText = clueText;
    }

    public EscapeClue(EscapePuzzle escapePuzzle, User player, String clueText, Integer clueOrder) {
        this(escapePuzzle, player, clueText);
        this.clueOrder = clueOrder;
    }

    // Révèle l'indice
    public void reveal() {
        this.isRevealed = true;
        this.revealedAt = LocalDateTime.now();
    }

    // Masque l'indice
    public void hide() {
        this.isRevealed = false;
        this.revealedAt = null;
    }

    // Getters et Setters
    public Long getId() {
        return id;
    }

    // Définit ID
    public void setId(Long id) {
        this.id = id;
    }

    // Retourne évasion puzzle
    public EscapePuzzle getEscapePuzzle() {
        return escapePuzzle;
    }

    // Définit évasion puzzle
    public void setEscapePuzzle(EscapePuzzle escapePuzzle) {
        this.escapePuzzle = escapePuzzle;
    }

    // Retourne joueur
    public User getPlayer() {
        return player;
    }

    // Définit joueur
    public void setPlayer(User player) {
        this.player = player;
    }

    // Retourne indice texte
    public String getClueText() {
        return clueText;
    }

    // Définit indice texte
    public void setClueText(String clueText) {
        this.clueText = clueText;
    }

    // Retourne indice ordre
    public Integer getClueOrder() {
        return clueOrder;
    }

    // Définit indice ordre
    public void setClueOrder(Integer clueOrder) {
        this.clueOrder = clueOrder;
    }

    // Retourne révélé
    public Boolean getIsRevealed() {
        return isRevealed;
    }

    // Définit révélé
    public void setIsRevealed(Boolean isRevealed) {
        this.isRevealed = isRevealed;
    }

    // Retourne révélé à
    public LocalDateTime getRevealedAt() {
        return revealedAt;
    }

    // Définit révélé à
    public void setRevealedAt(LocalDateTime revealedAt) {
        this.revealedAt = revealedAt;
    }

    // Retourne créé à
    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    // Définit créé à
    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    // Représentation texte
    @Override
    public String toString() {
        return "EscapeClue{" +
                "id=" + id +
                ", player=" + player.getUsername() +
                ", clueText='" + clueText + '\'' +
                ", isRevealed=" + isRevealed +
                '}';
    }
}

