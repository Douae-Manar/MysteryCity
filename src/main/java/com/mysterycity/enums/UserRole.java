package com.mysterycity.enums;

/**
 * ============================================================================
 * UserRole — Rôle d'un utilisateur dans la plateforme.
 * ============================================================================
 * Référence cahier des charges §3 (Acteurs) :
 *   - PLAYER : joueur connecté, peut jouer aux mini-jeux
 *   - ADMIN  : administrateur, gère les défis et questions (RG08, RG10)
 *
 * Règle RG10 : le rôle ADMIN n'est JAMAIS attribué automatiquement à
 * l'inscription. Il est défini directement en base (voir data.sql).
 * ============================================================================
 */
public enum UserRole {

    PLAYER,
    ADMIN
}
