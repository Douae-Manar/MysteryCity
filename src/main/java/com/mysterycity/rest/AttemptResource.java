package com.mysterycity.rest;

import com.mysterycity.bean.UtilisateurSession;
import com.mysterycity.dao.AttemptDAO;
import com.mysterycity.dto.AttemptAnswerDTO;
import com.mysterycity.dto.AttemptDTO;
import com.mysterycity.entity.Attempt;
import com.mysterycity.entity.AttemptAnswer;
import com.mysterycity.service.SoloGameService;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.Map;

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

    // Utilisateur connecté
    private Long utilisateurConnecte() {
        return session.exigerUtilisateur();
    }

    // Démarre tentative
    @POST
    public Response startAttempt(@QueryParam("challengeId") Long challengeId) {
        Long userId = utilisateurConnecte();
        try {
            Attempt attempt = gameService.startAttempt(userId, challengeId);
            return Response.status(Response.Status.CREATED).entity(AttemptDTO.from(attempt)).build();
        } catch (IllegalArgumentException e) {
            throw new BadRequestException(e.getMessage());
        }
    }

    // Mes tentatives
    @GET
    @Path("/me")
    public Response mesTentatives() {
        Long userId = utilisateurConnecte();
        return Response.ok(attemptDAO.findByUser(userId).stream()
                .map(AttemptDTO::from).toList()).build();
    }

    // Tentative par ID
    @GET
    @Path("/{id}")
    public Response getAttempt(@PathParam("id") Long id) {
        Long userId = utilisateurConnecte();
        Attempt attempt = attemptDAO.findById(id)
                .orElseThrow(() -> new NotFoundException("Tentative introuvable"));
        if (attempt.getUser() == null || !attempt.getUser().getId().equals(userId)) {
            throw new ForbiddenException("Tentative d'un autre utilisateur");
        }
        return Response.ok(AttemptDTO.from(attempt)).build();
    }

    // Soumet réponse
    @POST
    @Path("/{id}/answers")
    public Response submitAnswer(@PathParam("id") Long id, AnswerRequest request) {
        verifierProprietaire(id);
        try {
            AttemptAnswer answer = gameService.submitAnswer(
                    id, request.getQuestionId(), request.getUserAnswer());
            return Response.ok(AttemptAnswerDTO.from(answer)).build();
        } catch (IllegalArgumentException | IllegalStateException e) {
            throw new BadRequestException(e.getMessage());
        }
    }

    // Termine tentative
    @PATCH
    @Path("/{id}")
    public Response completeAttempt(@PathParam("id") Long id, Map<String, Object> body) {
        verifierProprietaire(id);
        if (body == null || !Boolean.TRUE.equals(body.get("completed"))) {
            throw new BadRequestException("completed=true requis");
        }
        try {
            Attempt attempt = gameService.completeAttempt(id);
            return Response.ok(AttemptDTO.from(attempt)).build();
        } catch (IllegalArgumentException | IllegalStateException e) {
            throw new BadRequestException(e.getMessage());
        }
    }

    // Vérifie propriétaire
    private void verifierProprietaire(Long attemptId) {
        Long userId = utilisateurConnecte();
        Attempt attempt = attemptDAO.findById(attemptId)
                .orElseThrow(() -> new NotFoundException("Tentative introuvable"));
        if (attempt.getUser() == null || !attempt.getUser().getId().equals(userId)) {
            throw new ForbiddenException("Tentative d'un autre utilisateur");
        }
    }

    public static class AnswerRequest {
        private Long questionId;
        private String userAnswer;

        // Retourne question ID
        public Long getQuestionId() { return questionId; }
        // Définit question ID
        public void setQuestionId(Long questionId) { this.questionId = questionId; }
        // Retourne utilisateur réponse
        public String getUserAnswer() { return userAnswer; }
        // Définit utilisateur réponse
        public void setUserAnswer(String userAnswer) { this.userAnswer = userAnswer; }
    }
}
