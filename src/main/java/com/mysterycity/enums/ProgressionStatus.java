package com.mysterycity.enums;

/**
 * ============================================================================
 * ProgressionStatus — État d'une étape pour un joueur donné.
 * ============================================================================
 * Référence cahier des charges §12.2 (Progression.java) :
 *   - LOCKED     : étape non débloquée (RG05 — étape précédente non réussie)
 *   - AVAILABLE  : étape débloquée et jouable
 *   - COMPLETED  : étape réussie au moins une fois (RG06 — XP déjà attribués)
 *
 * Logique gérée par ProgressionService (Membre 2).
 * ============================================================================
 */
public enum ProgressionStatus {

    /** Étape verrouillée : l'étape précédente n'a pas encore été réussie */
    LOCKED,

    /** Étape débloquée et jouable par le joueur */
    AVAILABLE,

    /** Étape déjà réussie au moins une fois — XP déjà attribués (RG06) */
    COMPLETED
}
