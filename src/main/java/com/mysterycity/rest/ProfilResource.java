package com.mysterycity.rest;

import com.mysterycity.bean.UtilisateurSession;
import com.mysterycity.dao.UserDAO;
import com.mysterycity.dto.UserDTO;
import com.mysterycity.entity.User;
import com.mysterycity.service.UserService;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

@RequestScoped
@Path("/me")
@Produces(MediaType.APPLICATION_JSON)
public class ProfilResource {

    @Inject
    private UserService userService;

    @Inject
    private UserDAO userDAO;

    @Inject
    private UtilisateurSession session;

    // Profil courant
    @GET
    public Response getCurrentUser() {
        if (!session.estConnecte()) {
            throw new NotAuthorizedException("Non authentifié");
        }
        User user = userService.getUserById(session.getIdUtilisateur())
                .orElseThrow(() -> new NotFoundException("Utilisateur introuvable"));
        return Response.ok(UserDTO.from(user)).build();
    }

    // Modifie le profil
    @PUT
    @jakarta.transaction.Transactional
    public Response updateCurrentUser(User donnees) {
        if (!session.estConnecte()) {
            throw new NotAuthorizedException("Non authentifié");
        }
        if (donnees == null) {
            throw new BadRequestException("Corps de requête manquant");
        }
        User actuel = userService.getUserById(session.getIdUtilisateur())
                .orElseThrow(() -> new NotFoundException("Utilisateur introuvable"));
        if (donnees.getUsername() != null) {
            String u = donnees.getUsername().trim();
            if (u.length() < 3 || u.length() > 50 || !u.matches("[A-Za-z0-9_-]+")) {
                return Response.status(Response.Status.BAD_REQUEST)
                        .entity(java.util.Map.of("erreur", "username_invalide_3_50_alphanum"))
                        .build();
            }
            var conflit = userDAO.findByUsername(u);
            if (conflit.isPresent() && !conflit.get().getId().equals(actuel.getId())) {
                return Response.status(Response.Status.CONFLICT)
                        .entity(java.util.Map.of("erreur", "username_pris")).build();
            }
            actuel.setUsername(u);
        }
        if (donnees.getEmail() != null) {
            String e = donnees.getEmail().trim().toLowerCase();
            if (!e.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
                return Response.status(Response.Status.BAD_REQUEST)
                        .entity(java.util.Map.of("erreur", "email_invalide")).build();
            }
            var conflit = userDAO.findByEmail(e);
            if (conflit.isPresent() && !conflit.get().getId().equals(actuel.getId())) {
                return Response.status(Response.Status.CONFLICT)
                        .entity(java.util.Map.of("erreur", "email_deja_utilise")).build();
            }
            actuel.setEmail(e);
        }
        if (donnees.getLightMode() != null) actuel.setLightMode(donnees.getLightMode());
        return Response.ok(UserDTO.from(userService.updateUser(actuel))).build();
    }

    // Change mot de passe
    @PUT
    @Path("/password")
    public Response changerMotDePasse(java.util.Map<String, String> donnees) {
        if (!session.estConnecte()) {
            throw new NotAuthorizedException("Non authentifié");
        }
        if (donnees == null) {
            throw new BadRequestException("Corps de requête manquant");
        }
        boolean ok = userService.changerMotDePasse(session.getIdUtilisateur(),
                donnees.get("ancienMotDePasse"), donnees.get("nouveauMotDePasse"));
        if (!ok) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity(java.util.Map.of("erreur", "ancien_mot_de_passe_incorrect_ou_nouveau_trop_court"))
                    .build();
        }
        return Response.noContent().build();
    }
}
