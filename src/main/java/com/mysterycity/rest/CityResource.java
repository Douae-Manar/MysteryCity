package com.mysterycity.rest;

import com.mysterycity.bean.UtilisateurSession;
import com.mysterycity.dao.AttemptDAO;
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

    /**
     * État de la ville pour l'utilisateur connecté.
     * GET /api/city → 200 ou 401
     */
    @GET
    public Response getCityState() {
        Long userId = utilisateurConnecte();

        Map<String, Object> cityState = new HashMap<>();
        Map<String, Object> levels = new HashMap<>();
        levels.put("level1", getLevel1State(userId));
        levels.put("level2", getLevel2State(userId));
        levels.put("level3", getLevel3State(userId));
        cityState.put("levels", levels);

        return Response.ok(cityState).build();
    }

    private Long utilisateurConnecte() {
        return utilisateurSession.exigerUtilisateur();
    }

    /**
     * Niveau 1 (Explorer) — les 4 lieux solo dans l'ordre de parcours.
     */
    private Map<String, Object> getLevel1State(Long userId) {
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
            boolean debloque = location == Progression.Location.BIBLIOTHEQUE || precedentTermine;

            Map<String, Object> loc = new HashMap<>();
            loc.put("name", lieu[1]);
            loc.put("location", location.name());
            loc.put("gameType", lieu[2]);
            loc.put("level", 1);
            loc.put("unlocked", debloque);
            loc.put("completed", termine);
            loc.put("status", termine ? "COMPLETED" : (debloque ? "AVAILABLE" : "LOCKED"));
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
    private Map<String, Object> getLevel2State(Long userId) {
        Map<String, Object> level2 = new HashMap<>();
        level2.put("name", "Démasquer");
        level2.put("game", "Le Traître");

        boolean niveau1Termine = ORDRE_LIEUX.stream().allMatch(l -> lieuTermine(userId, l));
        level2.put("unlocked", niveau1Termine);
        level2.put("completed", gameSessionDAO.hasCompletedSession(userId, GameSession.GameType.TRAITOR));
        level2.put("status", Boolean.TRUE.equals(level2.get("completed")) ? "COMPLETED"
                : (niveau1Termine ? "AVAILABLE" : "LOCKED"));

        return level2;
    }

    /**
     * Niveau 3 (Collaborer) — Escape Room, débloquée quand Le Traître est terminé.
     */
    private Map<String, Object> getLevel3State(Long userId) {
        Map<String, Object> level3 = new HashMap<>();
        level3.put("name", "Collaborer");
        level3.put("game", "Escape Room");

        boolean debloque = gameSessionDAO.hasCompletedSession(userId, GameSession.GameType.TRAITOR);
        boolean termine = gameSessionDAO.hasCompletedSession(userId, GameSession.GameType.ESCAPE_ROOM);
        level3.put("unlocked", debloque);
        level3.put("completed", termine);
        level3.put("status", termine ? "COMPLETED" : (debloque ? "AVAILABLE" : "LOCKED"));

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
