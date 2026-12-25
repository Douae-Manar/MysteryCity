package com.mysterycity.rest;

import com.mysterycity.bean.UtilisateurSession;
import com.mysterycity.dao.AttemptDAO;
import com.mysterycity.entity.Attempt;
import com.mysterycity.entity.AttemptAnswer;
import com.mysterycity.entity.Question;
import com.mysterycity.service.SoloGameService;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.List;
import java.util.Optional;

/**
 * Endpoint REST des tentatives de jeu solo — contrat du cahier des charges.
 * Base path: /api/attempts — authentification par session.
 */
@RequestScoped
@Path("/attempts")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class AttemptResource {

    @Inject
    private UtilisateurSession session;

    @Inject
    private SoloGameService gameService;

    @Inject
    private AttemptDAO attemptDAO;

    private Long utilisateurConnecte() {
        return session.exigerUtilisateur();
    }

    /**
     * Démarre une tentative — POST /api/attempts?challengeId=1 → 201.
     */
    @POST
    public Response startAttempt(@QueryParam("challengeId") Long challengeId) {
        Long userId = utilisateurConnecte();
        try {
            Attempt attempt = gameService.startAttempt(userId, challengeId);
            return Response.status(Response.Status.CREATED).entity(attempt).build();
        } catch (IllegalArgumentException e) {
            throw new BadRequestException(e.getMessage());
        }
    }

    /**
     * Liste les tentatives du joueur connecté — GET /api/attempts/me → 200.
     */
    @GET
    @Path("/me")
    public Response mesTentatives() {
        Long userId = utilisateurConnecte();
        return Response.ok(attemptDAO.findByUser(userId)).build();
    }

    /**
     * Détail d'une tentative — GET /api/attempts/{id} → 200, 403 ou 404.
     */
    @GET
    @Path("/{id}")
    public Response getAttempt(@PathParam("id") Long id) {
        Long userId = utilisateurConnecte();
        Attempt attempt = attemptDAO.findById(id)
                .orElseThrow(() -> new NotFoundException("Tentative introuvable"));
        if (attempt.getUser() == null || !attempt.getUser().getId().equals(userId)) {
            throw new ForbiddenException("Tentative d'un autre utilisateur");
        }
        return Response.ok(attempt).build();
    }

    /**
     * Soumet une réponse — POST /api/attempts/{id}/answers → 200.
     * Corps : {"questionId": 1, "userAnswer": "B"}
     */
    @POST
    @Path("/{id}/answers")
    public Response submitAnswer(@PathParam("id") Long id, AnswerRequest request) {
        verifierProprietaire(id);
        try {
            AttemptAnswer answer = gameService.submitAnswer(
                    id, request.getQuestionId(), request.getUserAnswer());
            return Response.ok(answer).build();
        } catch (IllegalArgumentException | IllegalStateException e) {
            throw new BadRequestException(e.getMessage());
        }
    }

    /**
     * Termine une tentative — POST /api/attempts/{id}/complete → 200.
     */
    @POST
    @Path("/{id}/complete")
    public Response completeAttempt(@PathParam("id") Long id) {
        verifierProprietaire(id);
        try {
            Attempt attempt = gameService.completeAttempt(id);
            return Response.ok(attempt).build();
        } catch (IllegalArgumentException | IllegalStateException e) {
            throw new BadRequestException(e.getMessage());
        }
    }

    /** Vérifie que la tentative appartient à l'utilisateur connecté (403 sinon). */
    private void verifierProprietaire(Long attemptId) {
        Long userId = utilisateurConnecte();
        Attempt attempt = attemptDAO.findById(attemptId)
                .orElseThrow(() -> new NotFoundException("Tentative introuvable"));
        if (attempt.getUser() == null || !attempt.getUser().getId().equals(userId)) {
            throw new ForbiddenException("Tentative d'un autre utilisateur");
        }
    }

    /** Corps de la soumission d'une réponse. */
    public static class AnswerRequest {
        private Long questionId;
        private String userAnswer;

        public Long getQuestionId() { return questionId; }
        public void setQuestionId(Long questionId) { this.questionId = questionId; }
        public String getUserAnswer() { return userAnswer; }
        public void setUserAnswer(String userAnswer) { this.userAnswer = userAnswer; }
    }
}
