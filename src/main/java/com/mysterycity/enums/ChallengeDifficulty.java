package com.mysterycity.enums;

/**
 * ============================================================================
 * ChallengeDifficulty — Niveau de difficulté d'un défi (Mystery City).
 * ============================================================================
 * Référence cahier des charges §6.2 & §13 : FACILE, MOYENNE, DIFFICILE.
 * Sert dans l'affichage joueur (badge coloré) et dans la gestion administrateur.
 *
 * Bonnes pratiques Jakarta EE / Java :
 *   - Méthodes JavaBean getLabel(), getCssClass(), etc. pour une utilisation
 *     directe et sécurisée en Expression Language (${challenge.difficulty.label}).
 *   - Méthodes d'aide type-safe pour éviter toute exception de désérialisation
 *     ou de coercition EL (ELSupport.coerceToEnum).
 * ============================================================================
 */
public enum ChallengeDifficulty {

    FACILE("Facile", "diff-easy"),
    MOYENNE("Moyen", "diff-medium"),
    DIFFICILE("Difficile", "diff-hard");

    private final String label;
    private final String cssClass;

    ChallengeDifficulty(String label, String cssClass) {
        this.label = label;
        this.cssClass = cssClass;
    }

    /**
     * Libellé lisible en français pour la vue JSP (${challenge.difficulty.label}).
     */
    public String getLabel() {
        return label;
    }

    /**
     * Classe CSS associée pour les badges de difficulté (${challenge.difficulty.cssClass}).
     */
    public String getCssClass() {
        return cssClass;
    }

    public boolean isFacile() {
        return this == FACILE;
    }

    public boolean isMoyenne() {
        return this == MOYENNE;
    }

    public boolean isDifficile() {
        return this == DIFFICILE;
    }
}
