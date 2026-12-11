package com.mysterycity.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import java.time.LocalDateTime;

/**
 * Entité représentant un indice pour une énigme de l'Escape Room.
 * Chaque joueur ne voit qu'une partie des indices pour forcer la coopération.
 */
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

    /**
     * Révèle l'indice au joueur.
     */
    public void reveal() {
        this.isRevealed = true;
        this.revealedAt = LocalDateTime.now();
    }

    /**
     * Masque l'indice (réinitialisation).
     */
    public void hide() {
        this.isRevealed = false;
        this.revealedAt = null;
    }

    // Getters et Setters
    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public EscapePuzzle getEscapePuzzle() {
        return escapePuzzle;
    }

    public void setEscapePuzzle(EscapePuzzle escapePuzzle) {
        this.escapePuzzle = escapePuzzle;
    }

    public User getPlayer() {
        return player;
    }

    public void setPlayer(User player) {
        this.player = player;
    }

    public String getClueText() {
        return clueText;
    }

    public void setClueText(String clueText) {
        this.clueText = clueText;
    }

    public Integer getClueOrder() {
        return clueOrder;
    }

    public void setClueOrder(Integer clueOrder) {
        this.clueOrder = clueOrder;
    }

    public Boolean getIsRevealed() {
        return isRevealed;
    }

    public void setIsRevealed(Boolean isRevealed) {
        this.isRevealed = isRevealed;
    }

    public LocalDateTime getRevealedAt() {
        return revealedAt;
    }

    public void setRevealedAt(LocalDateTime revealedAt) {
        this.revealedAt = revealedAt;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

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
