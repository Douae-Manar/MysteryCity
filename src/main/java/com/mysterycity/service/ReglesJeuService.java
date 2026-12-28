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

@ApplicationScoped
public class ReglesJeuService {

    // Clés connues avec défaut
    private static final Map<String, Long> DEFAUTS = new LinkedHashMap<>();
    static {
        DEFAUTS.put("duree_instructions", 20L); // Intro avant attribution des rôles
        DEFAUTS.put("duree_role_reveal", 10L); // Révélation des rôles
        DEFAUTS.put("duree_investigation", 45L); // Discussion + enquêtes (45 s)
        DEFAUTS.put("duree_debat", 45L); // Débat (45 s)
        DEFAUTS.put("duree_vote", 30L); // Phase de vote (30 s)
        DEFAUTS.put("duree_resultat", 8L); // Affichage du résultat (8 s)
        DEFAUTS.put("delai_invites_secondes", 7L); // Délai avant départ auto (inviter des amis)
        DEFAUTS.put("duree_escape", 300L); // Escape Room: 5 min
        DEFAUTS.put("nb_enigmes_escape", 7L); // Escape: énigmes par partie
        DEFAUTS.put("enigmes_requises_escape", 4L); // Escape: min résolues pour sortir
        DEFAUTS.put("essais_par_enigme", 3L); // Escape: essais d'équipe par énigme
        DEFAUTS.put("xp_par_niveau", 100L); // Base XP du calcul de niveau
        DEFAUTS.put("xp_pre_victoire", 120L); // Traître: 1re victoire
        DEFAUTS.put("xp_victoire_suivante", 30L); // Traître: victoires suivantes
        DEFAUTS.put("xp_defaite", 10L); // Traître: défaite
        DEFAUTS.put("xp_escape_pre", 150L); // Escape: 1re victoire
        DEFAUTS.put("xp_escape_suivante", 50L); // Escape: victoires suivantes
    }

    @Inject
    private ParametreJeuDAO parametreJeuDAO;

    // Lit règle entière
    public int entier(String cle) {
        return (int) parametreJeuDAO.getLong(cle, DEFAUTS.getOrDefault(cle, 0L));
    }

    // Toutes les règles
    public Map<String, Long> toutesLesRegles() {
        Map<String, Long> regles = new LinkedHashMap<>();
        DEFAUTS.forEach((cle, defaut) ->
                regles.put(cle, parametreJeuDAO.getLong(cle, defaut)));
        return regles;
    }

    // Modifie les règles
    @Transactional
    public void modifierRegles(Map<String, Object> nouvellesValeurs) {
        nouvellesValeurs.forEach((cle, brut) -> {
            if (!DEFAUTS.containsKey(cle) || !(brut instanceof Number nombre)) return;
            parametreJeuDAO.definir(cle, nombre.longValue());
        });
        User.XP_PAR_NIVEAU = entier("xp_par_niveau");
    }

    // Charge seuil niveau
    @Transactional
    public void chargerSeuilNiveau() {
        User.XP_PAR_NIVEAU = entier("xp_par_niveau");
    }
}

