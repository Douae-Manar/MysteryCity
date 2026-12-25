package com.mysterycity.service;

import com.mysterycity.dao.ParametreJeuDAO;
import com.mysterycity.entity.ParametreJeu;
import com.mysterycity.entity.User;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Règles de jeu configurables par l'admin — BK-20 (seuils et durées).
 * Les clés connues ont une valeur par défaut ; l'admin peut les modifier
 * via PUT /api/admin/regles. Toute clé inconnue est ignorée.
 */
@ApplicationScoped
public class ReglesJeuService {

    // Clés connues → valeur par défaut (secondes ou points d'XP)
    private static final Map<String, Long> DEFAUTS = new LinkedHashMap<>();
    static {
        DEFAUTS.put("duree_instructions", 20L);     // Intro avant attribution des rôles
        DEFAUTS.put("duree_role_reveal", 10L);       // Révélation des rôles
        DEFAUTS.put("duree_investigation", 90L);     // Discussion + enquêtes (1 min 30)
        DEFAUTS.put("duree_debat", 90L);             // Débat (1 min 30)
        DEFAUTS.put("duree_vote", 30L);              // Phase de vote (30 s)
        DEFAUTS.put("duree_resultat", 8L);           // Affichage du résultat (8 s)
        DEFAUTS.put("delai_invites_secondes", 7L);   // Délai avant départ auto (inviter des amis)
        DEFAUTS.put("duree_escape", 420L);           // Escape Room : 7 min
        DEFAUTS.put("nb_enigmes_escape", 7L);        // Escape : énigmes par partie
        DEFAUTS.put("enigmes_requises_escape", 4L);  // Escape : min résolues pour sortir
        DEFAUTS.put("essais_par_enigme", 3L);        // Escape : essais d'équipe par énigme
        DEFAUTS.put("xp_par_niveau", 100L);          // Base XP du calcul de niveau
        DEFAUTS.put("xp_pre_victoire", 120L);        // Traître : 1re victoire
        DEFAUTS.put("xp_victoire_suivante", 30L);    // Traître : victoires suivantes
        DEFAUTS.put("xp_defaite", 10L);              // Traître : défaite
        DEFAUTS.put("xp_escape_pre", 150L);          // Escape : 1re victoire
        DEFAUTS.put("xp_escape_suivante", 50L);      // Escape : victoires suivantes
    }

    @Inject
    private ParametreJeuDAO parametreJeuDAO;

    /** Valeur entière d'une clé connue (défaut si non définie en base). */
    public int entier(String cle) {
        return (int) parametreJeuDAO.getLong(cle, DEFAUTS.getOrDefault(cle, 0L));
    }

    /** Toutes les clés connues avec leur valeur effective. */
    public Map<String, Long> toutesLesRegles() {
        Map<String, Long> regles = new LinkedHashMap<>();
        DEFAUTS.forEach((cle, defaut) ->
                regles.put(cle, parametreJeuDAO.getLong(cle, defaut)));
        return regles;
    }

    /**
     * Met à jour les clés fournies (clés inconnues ignorées).
     * Applique aussi le seuil XP de niveau sur l'entité User.
     */
    @Transactional
    public void modifierRegles(Map<String, Object> nouvellesValeurs) {
        nouvellesValeurs.forEach((cle, brut) -> {
            if (!DEFAUTS.containsKey(cle) || !(brut instanceof Number nombre)) return;
            parametreJeuDAO.definir(cle, nombre.longValue());
        });
        User.XP_PAR_NIVEAU = entier("xp_par_niveau");
    }

    /** Charge le seuil de niveau depuis la base (appelé au démarrage). */
    @Transactional
    public void chargerSeuilNiveau() {
        User.XP_PAR_NIVEAU = entier("xp_par_niveau");
    }
}
