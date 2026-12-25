package com.mysterycity.rest;

import com.mysterycity.bean.UtilisateurSession;
import com.mysterycity.dao.FeedbackDAO;
import com.mysterycity.dao.GameSessionDAO;
import com.mysterycity.dao.SessionPlayerDAO;
import com.mysterycity.dao.UserDAO;
import com.mysterycity.entity.Feedback;
import com.mysterycity.entity.GameSession;
import com.mysterycity.entity.SessionPlayer;
import com.mysterycity.entity.User;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.Map;
import java.util.Optional;

/**
 * Endpoint REST pour les feedbacks/évaluations — BK-18.
 * Un seul avis par joueur et par partie (sessionId).
 * Authentification par cookie de session (TP3).
 * Base path: /api/feedback (contrat du cahier des charges)
 */
@RequestScoped
@Path("/feedback")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class FeedbackResource {

    private static final int NOTE_MAX = 5;
    private static final int COMMENTAIRE_MAX = 500;

    @Inject
    private FeedbackDAO feedbackDAO;

    @Inject
    private GameSessionDAO gameSessionDAO;

    @Inject
    private SessionPlayerDAO sessionPlayerDAO;

    @Inject
    private UserDAO userDAO;

    @Inject
    private UtilisateurSession session;

    /**
     * POST /api/feedback — Dépose un avis sur une partie.
     * Corps : { sessionId, rating (1-5), comment (<= 500 car.) }
     * Erreurs : 400 validation, 401 non connecté, 403 non joueur de la partie,
     * 404 partie inconnue, 409 avis déjà donné.
     */
    @POST
    @Transactional
    public Response createFeedback(Map<String, Object> donnees) {
        Long userId = session.getIdUtilisateur();
        if (userId == null) return Reponses.nonAutorise();

        Object sessionIdObj = donnees.get("sessionId");
        Object ratingObj = donnees.get("rating");
        if (sessionIdObj == null || ratingObj == null) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity(Map.of("erreur", "sessionId et rating requis")).build();
        }

        Long sessionId = ((Number) sessionIdObj).longValue();
        int rating = ((Number) ratingObj).intValue();
        String commentaire = donnees.get("comment") != null
                ? donnees.get("comment").toString() : null;

        if (rating < 1 || rating > NOTE_MAX) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity(Map.of("erreur", "rating doit être entre 1 et 5")).build();
        }
        if (commentaire != null && commentaire.length() > COMMENTAIRE_MAX) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity(Map.of("erreur", "comment trop long (max 500 caractères)")).build();
        }

        Optional<GameSession> optSession = gameSessionDAO.findById(sessionId);
        if (optSession.isEmpty()) {
            return Response.status(Response.Status.NOT_FOUND)
                    .entity(Map.of("erreur", "partie_introuvable")).build();
        }
        GameSession partie = optSession.get();

        // Le joueur doit avoir participé à la partie
        Response refus = verifierParticipant(partie, userId);
        if (refus != null) return refus;

        // Un seul avis par joueur et par partie — BK-18
        if (feedbackDAO.existsByUserAndSession(userId, sessionId)) {
            return Response.status(Response.Status.CONFLICT)
                    .entity(Map.of("erreur", "avis_deja_donne")).build();
        }

        User user = userDAO.findById(userId).orElseThrow();
        Feedback feedback = new Feedback(user, Feedback.FeedbackType.GAME_RATING,
                modeDepuisType(partie.getGameType()), rating, commentaire);
        feedback.setSessionId(sessionId);
        Feedback cree = feedbackDAO.create(feedback);
        return Response.status(Response.Status.CREATED).entity(cree).build();
    }

    /**
     * POST /api/feedback/game — Avis sur un jeu solo (sans sessionId).
     * Corps : { gameType, rating (1-5), comment (<= 500 car.) }
     * Permet de noter chaque partie solo avant de passer au jeu suivant.
     */
    @POST
    @Path("/game")
    @Transactional
    public Response createGameFeedback(Map<String, Object> donnees) {
        Long userId = session.getIdUtilisateur();
        if (userId == null) return Reponses.nonAutorise();

        Object gameTypeObj = donnees.get("gameType");
        Object ratingObj = donnees.get("rating");
        if (gameTypeObj == null || ratingObj == null) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity(Map.of("erreur", "gameType et rating requis")).build();
        }

        String gameType = gameTypeObj.toString().toUpperCase();
        int rating = ((Number) ratingObj).intValue();
        String commentaire = donnees.get("comment") != null
                ? donnees.get("comment").toString() : null;

        if (rating < 1 || rating > NOTE_MAX) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity(Map.of("erreur", "rating doit être entre 1 et 5")).build();
        }
        if (commentaire != null && commentaire.length() > COMMENTAIRE_MAX) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity(Map.of("erreur", "comment trop long (max 500 caractères)")).build();
        }

        User user = userDAO.findById(userId).orElseThrow();
        Feedback.GameMode mode = switch (gameType) {
            case "QUIZ", "MEMORY", "ENIGME" -> Feedback.GameMode.SOLO;
            case "TRAITOR", "ESCAPE_ROOM" -> Feedback.GameMode.COLLECTIVE;
            default -> Feedback.GameMode.SOLO;
        };
        Feedback feedback = new Feedback(user, Feedback.FeedbackType.GAME_RATING,
                mode, rating, commentaire);
        feedback.setSessionId(null); // solo : pas de session multijoueur
        Feedback cree = feedbackDAO.create(feedback);
        return Response.status(Response.Status.CREATED).entity(cree).build();
    }

    /**
     * GET /api/feedback/mine — Les avis de l'utilisateur connecté.
     */
    @GET
    @Path("/mine")
    public Response getMyFeedbacks() {
        Long userId = session.getIdUtilisateur();
        if (userId == null) return Reponses.nonAutorise();
        return Response.ok(feedbackDAO.findByUser(userId)).build();
    }

    /**
     * GET /api/feedback/session/{sessionId} — Avis d'une partie (participants).
     */
    @GET
    @Path("/session/{sessionId}")
    public Response getSessionFeedbacks(@PathParam("sessionId") Long sessionId) {
        Long userId = session.getIdUtilisateur();
        if (userId == null) return Reponses.nonAutorise();

        Optional<GameSession> opt = gameSessionDAO.findById(sessionId);
        if (opt.isEmpty()) {
            return Response.status(Response.Status.NOT_FOUND)
                    .entity(Map.of("erreur", "partie_introuvable")).build();
        }
        Response refus = verifierParticipant(opt.get(), userId);
        if (refus != null) return refus;
        return Response.ok(feedbackDAO.findBySession(sessionId)).build();
    }

    /**
     * DELETE /api/feedback/{id} — Supprime son propre avis.
     */
    @DELETE
    @Path("/{id}")
    @Transactional
    public Response deleteFeedback(@PathParam("id") Long id) {
        Long userId = session.getIdUtilisateur();
        if (userId == null) return Reponses.nonAutorise();

        Optional<Feedback> opt = feedbackDAO.findById(id);
        if (opt.isEmpty() || !opt.get().getUser().getId().equals(userId)) {
            return Response.status(Response.Status.NOT_FOUND).build();
        }
        feedbackDAO.deleteById(id);
        return Response.noContent().build();
    }

    // ------------------------------------------------------------------

    /** Retourne 403 si l'utilisateur n'a pas participé à la partie, sinon null.
     *  Les joueurs éliminés/spectateurs peuvent aussi noter leur partie. */
    private Response verifierParticipant(GameSession partie, Long userId) {
        boolean participant = partie.getPlayers().stream()
                .anyMatch(p -> p.getPlayer() != null && p.getPlayer().getId().equals(userId)
                        && p.getStatus() != SessionPlayer.PlayerStatus.LEFT);
        return participant ? null
                : Response.status(Response.Status.FORBIDDEN)
                        .entity(Map.of("erreur", "non_joueur")).build();
    }

    private Feedback.GameMode modeDepuisType(GameSession.GameType type) {
        return switch (type) {
            case QUIZ, MEMORY, ENIGME -> Feedback.GameMode.SOLO;
            default -> Feedback.GameMode.COLLECTIVE;
        };
    }
}
