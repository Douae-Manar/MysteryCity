package com.mysterycity.enums;

/**
 * ============================================================================
 * WidgetType — Type de widget d'affichage pour une question/énigme.
 * ============================================================================
 * Permet à l'interface (JSP + JS) de choisir le composant visuel le plus
 * adapté au type de réponse attendu, au lieu d'un banal champ texte.
 *
 * Valeurs :
 *   - RADIO      : QCM classique (boutons radio A/B/C/D) — pour le Quiz
 *   - NUMPAD     : pavé numérique cliquable (chiffres + retour + valider)
 *   - YESNO      : deux gros boutons Oui / Non
 *   - SEQUENCE   : glisser-déposer pour ordonner une suite
 *   - TEXT       : champ texte libre (fallback)
 *
 * Côté serveur, ce champ n'affecte que l'affichage : la correction se fait
 * toujours en comparant la valeur normalisée (LogicService.normalize, SC10).
 * ============================================================================
 */
public enum WidgetType {

    /** QCM : 4 options A/B/C/D sous forme de cartes cliquables (Quiz) */
    RADIO,

    /** Pavé numérique cliquable pour les énigmes à réponse chiffrée */
    NUMPAD,

    /** Boutons Oui / Non pour les énigmes booléennes */
    YESNO,

    /** Glisser-déposer pour ordonner une séquence (suite logique) */
    SEQUENCE,

    /** Champ texte libre (par défaut) */
    TEXT
}
