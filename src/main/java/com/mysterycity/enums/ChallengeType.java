package com.mysterycity.enums;

/**
 * ============================================================================
 * ChallengeType — Type de mini-jeu proposé par une étape de la ville.
 * ============================================================================
 * Référence cahier des charges §13 : QUIZ, MEMORY, LOGIC + ARENA (optionnelle).
 * Utiliser une enum Java rend le code type-safe (évite les String littérales).
 *
 * Bonnes pratiques Jakarta EE :
 *   - Persisté via @Enumerated(EnumType.STRING) dans JPA.
 *   - Fournit des getters JavaBean pour une intégration fluide et déclarative
 *     dans les JSP via EL (${challenge.type.submodeLabel}, ${challenge.type.bannerImage}).
 * ============================================================================
 */
public enum ChallengeType {

    /** Quiz de 5 questions QCM — Bibliothèque (BF06) */
    QUIZ("Quiz du Savoir", "bg_library_quiz.jpg", "quiz", "zone-QUIZ"),

    /** Memory de 6 paires — Forêt mystérieuse (BF07) */
    MEMORY("Memory 3D des Runes", "bg_forest_memory.jpg", "memory", "zone-MEMORY"),

    /** Défi objets cachés / énigmes — Laboratoire secret (BF08) */
    LOGIC("Objets Cachés d'Alchimie", "bg_lab_logic.jpg", "logic", "zone-LOGIC"),

    /** Épreuve de réflexes chronométrée — L'Arène céleste (BF09) */
    ARENA("Réflexes & Cibles Solaires", "bg_arena_challenge.jpg", "arena", "zone-ARENA");

    private final String submodeLabel;
    private final String bannerImage;
    private final String gameUrl;
    private final String zoneCssClass;

    ChallengeType(String submodeLabel, String bannerImage, String gameUrl, String zoneCssClass) {
        this.submodeLabel = submodeLabel;
        this.bannerImage = bannerImage;
        this.gameUrl = gameUrl;
        this.zoneCssClass = zoneCssClass;
    }

    public String getSubmodeLabel() {
        return submodeLabel;
    }

    public String getBannerImage() {
        return bannerImage;
    }

    public String getGameUrl() {
        return gameUrl;
    }

    public String getZoneCssClass() {
        return zoneCssClass;
    }
}
