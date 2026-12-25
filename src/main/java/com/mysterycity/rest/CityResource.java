package com.mysterycity.rest;

import com.mysterycity.bean.UtilisateurSession;
import com.mysterycity.dao.AttemptDAO;
import com.mysterycity.dao.DeblocageDAO;
import com.mysterycity.dao.GameSessionDAO;
import com.mysterycity.dao.ProgressionDAO;
import com.mysterycity.entity.GameSession;
import com.mysterycity.entity.Progression;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.*;

/**
 * Endpoint REST pour la progression dans la ville.
 * Retourne l'état des jeux (verrouillé, disponible, terminé) pour chaque utilisateur.
 * Base path: /api/city — GET /api/city
 * Conforme au TP REST : @RequestScoped, session utilisateur, exceptions HTTP.
 */
@RequestScoped
@Path("/city")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class CityResource {

    /** Ordre de parcours des lieux : Bibliothèque → Forêt → Laboratoire → Arène. */
    private static final List<Progression.Location> ORDRE_LIEUX = List.of(
            Progression.Location.BIBLIOTHEQUE,
            Progression.Location.FORET,
            Progression.Location.LABORATOIRE,
            Progression.Location.ARENE);

    @Inject
    private UtilisateurSession utilisateurSession;

    @Inject
    private ProgressionDAO progressionDAO;

    @Inject
    private AttemptDAO attemptDAO;

    @Inject
    private GameSessionDAO gameSessionDAO;

    @Inject
    private DeblocageDAO deblocageDAO;

    @Inject
    private com.mysterycity.dao.BlocageDAO blocageDAO;

    /**
     * État de la ville pour l'utilisateur connecté.
     * GET /api/city → 200 ou 401
     */
    @GET
    public Response getCityState() {
        Long userId = utilisateurConnecte();
        boolean admin = utilisateurSession.getUtilisateur() != null
                && utilisateurSession.getUtilisateur().getRole() == com.mysterycity.entity.User.UserRole.ADMIN;

        Map<String, Object> cityState = new HashMap<>();
        Map<String, Object> levels = new HashMap<>();
        levels.put("level1", getLevel1State(userId, admin));
        levels.put("level2", getLevel2State(userId, admin));
        levels.put("level3", getLevel3State(userId, admin));
        cityState.put("levels", levels);

        return Response.ok(cityState).build();
    }

    /**
     * État réel de chaque jeu pour un utilisateur donné — utilisé par
     * l'espace admin pour afficher la vraie situation d'un joueur
     * (LOCKED / AVAILABLE / COMPLETED), indépendamment de sa session.
     */
    public Map<String, String> etatParJeu(Long userId) {
        Map<String, String> etats = new HashMap<>();
        Object locations = getLevel1State(userId, false).get("locations");
        if (locations instanceof List<?> liste) {
            for (Object o : liste) {
                if (o instanceof Map<?, ?> m) {
                    etats.put(String.valueOf(m.get("location")), String.valueOf(m.get("status")));
                }
            }
        }
        etats.put("TRAITOR", String.valueOf(getLevel2State(userId, false).get("status")));
        etats.put("ESCAPE_ROOM", String.valueOf(getLevel3State(userId, false).get("status")));
        return etats;
    }

    private Long utilisateurConnecte() {
        return utilisateurSession.exigerUtilisateur();
    }

    /**
     * Niveau 1 (Explorer) — les 4 lieux solo dans l'ordre de parcours.
     */
    private Map<String, Object> getLevel1State(Long userId, boolean admin) {
        Map<String, Object> level1 = new HashMap<>();
        level1.put("name", "Explorer");
        level1.put("unlocked", true);

        String[][] lieux = {
                {"BIBLIOTHEQUE", "Bibliothèque", "Quiz"},
                {"FORET", "Forêt", "Memory"},
                {"LABORATOIRE", "Laboratoire", "Enigme"},
                {"ARENE", "Arène", "Arena"}
        };

        List<Map<String, Object>> locations = new ArrayList<>();
        boolean precedentTermine = true; // La Bibliothèque est toujours accessible
        for (String[] lieu : lieux) {
            Progression.Location location = Progression.Location.valueOf(lieu[0]);
            boolean termine = lieuTermine(userId, location);
            // Règle : tout est bloqué sauf le premier lieu ; chaque zone
            // se débloque en terminant la précédente. L'admin peut forcer
            // le déblocage (deblocage_admin) ou le blocage (blocage_admin,
            // qui prime sur tout).
            // Le compte admin n'est pas soumis à la règle de séquence.
            boolean debloque = admin
                    || location == Progression.Location.BIBLIOTHEQUE
                    || precedentTermine
                    || deblocageDAO.estDebloque(userId, location.name());
            // Le blocage admin prime sur TOUT, y compris une zone déjà terminée.
            boolean bloque = blocageDAO.estBloque(userId, location.name());
            if (bloque) {
                debloque = false;
            }

            Map<String, Object> loc = new HashMap<>();
            loc.put("name", lieu[1]);
            loc.put("location", location.name());
            loc.put("gameType", lieu[2]);
            loc.put("level", 1);
            loc.put("unlocked", debloque);
            loc.put("completed", termine);
            loc.put("status", bloque ? "LOCKED"
                    : termine ? "COMPLETED" : (debloque ? "AVAILABLE" : "LOCKED"));
            locations.add(loc);

            precedentTermine = termine;
        }

        level1.put("locations", locations);
        level1.put("completed", locations.stream()
                .allMatch(l -> Boolean.TRUE.equals(l.get("completed"))));
        return level1;
    }

    /**
     * Niveau 2 (Démasquer) — Le Traître, débloqué quand les 4 lieux du niveau 1
     * sont terminés (règle métier : une zone se débloque en réussissant le niveau précédent).
     */
    private Map<String, Object> getLevel2State(Long userId, boolean admin) {
        Map<String, Object> level2 = new HashMap<>();
        level2.put("name", "Démasquer");
        level2.put("game", "Le Traître");

        boolean niveau1Termine = ORDRE_LIEUX.stream().allMatch(l -> lieuTermine(userId, l));
        boolean niveau2Debloque = admin
                || niveau1Termine
                || deblocageDAO.estDebloque(userId, "TRAITOR");
        boolean niveau2Bloque = blocageDAO.estBloque(userId, "TRAITOR");
        if (niveau2Bloque) {
            niveau2Debloque = false;
        }
        level2.put("unlocked", niveau2Debloque);
        level2.put("completed", gameSessionDAO.hasCompletedSession(userId, GameSession.GameType.TRAITOR));
        level2.put("status", niveau2Bloque ? "LOCKED"
                : Boolean.TRUE.equals(level2.get("completed")) ? "COMPLETED"
                : (niveau2Debloque ? "AVAILABLE" : "LOCKED"));

        return level2;
    }

    /**
     * Niveau 3 (Collaborer) — Escape Room, débloquée quand Le Traître est terminé.
     */
    private Map<String, Object> getLevel3State(Long userId, boolean admin) {
        Map<String, Object> level3 = new HashMap<>();
        level3.put("name", "Collaborer");
        level3.put("game", "Escape Room");

        boolean debloque = admin
                || gameSessionDAO.hasCompletedSession(userId, GameSession.GameType.TRAITOR)
                || deblocageDAO.estDebloque(userId, "ESCAPE_ROOM");
        boolean bloque = blocageDAO.estBloque(userId, "ESCAPE_ROOM");
        if (bloque) {
            debloque = false;
        }
        boolean termine = gameSessionDAO.hasCompletedSession(userId, GameSession.GameType.ESCAPE_ROOM);
        level3.put("unlocked", debloque);
        level3.put("completed", termine);
        level3.put("status", bloque ? "LOCKED" : termine ? "COMPLETED" : (debloque ? "AVAILABLE" : "LOCKED"));
        return level3;
    }

    /**
     * Un lieu est terminé s'il existe au moins une tentative réussie
     * sur un défi actif de ce lieu.
     */
    private boolean lieuTermine(Long userId, Progression.Location location) {
        return attemptDAO.existsPassedAttemptForLocation(userId, location);
    }
}
