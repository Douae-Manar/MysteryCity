package com.mysterycity.rest;

import com.mysterycity.bean.UtilisateurSession;
import com.mysterycity.entity.GameSession;
import com.mysterycity.entity.SessionPlayer;
import com.mysterycity.entity.User;
import com.mysterycity.service.JeuTraitreService;
import com.mysterycity.service.MoteurPhaseService;
import com.mysterycity.service.SalleEvasionService;
import com.mysterycity.service.SalleService;
import com.mysterycity.websocket.SalleWebSocket;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;
import java.net.URI;
import java.util.HashMap;
import java.util.Map;

@RequestScoped
@Path("/rooms")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class SalleResource {

    @Inject
    private SalleService salleService;

    @Inject
    private JeuTraitreService jeuTraitreService;

    @Inject
    private MoteurPhaseService moteurPhase;

    @Inject
    private SalleEvasionService salleEvasionService;

    @Inject
    private UtilisateurSession session;

    @Inject
    private com.mysterycity.dao.BlocageDAO blocageDAO;

    @Context
    private UriInfo uriInfo;

    // Jeu bloqué pour l'utilisateur
    private boolean jeuBloque(User user, GameSession.GameType type) {
        return type == GameSession.GameType.TRAITOR
                ? blocageDAO.estBloque(user.getId(), "TRAITOR")
                : type == GameSession.GameType.ESCAPE_ROOM
                ? blocageDAO.estBloque(user.getId(), "ESCAPE_ROOM")
                : false;
    }

    // Création de rooms

    @POST
    public Response creerSalle(Map<String, Object> donnees) {
        User user = utilisateurConnecte();
        if (user == null) return Reponses.nonAutorise();

        String game = Reponses.texte(donnees, "game");
        Integer maxPlayers = Reponses.entier(donnees, "maxPlayers");
        Integer totalPlayers = Reponses.entier(donnees, "totalPlayers");
        boolean vsIA = Boolean.TRUE.equals(donnees.get("vsAI")) || totalPlayers != null;
        if (game == null || (maxPlayers == null && totalPlayers == null)) {
            return Reponses.erreurBadRequest("game et maxPlayers requis");
        }
        GameSession.GameType type;
        try {
            type = GameSession.GameType.valueOf(game.toUpperCase());
        } catch (IllegalArgumentException e) {
            return Reponses.erreurBadRequest("game invalide");
        }
        if (jeuBloque(user, type)) {
            return Response.status(Response.Status.FORBIDDEN)
                    .entity(Map.of("erreur", "jeu_bloque_par_admin")).build();
        }

        try {
            GameSession sessionJeu = vsIA
                    ? salleService.creerSalleAvecIA(user.getId(), type,
                            totalPlayers != null ? totalPlayers : maxPlayers,
                            Reponses.entier(donnees, "debateSeconds"))
                    : salleService.creerSalle(user.getId(), type, maxPlayers,
                            Reponses.entier(donnees, "debateSeconds"),
                            Boolean.TRUE.equals(donnees.get("fillWithBots")));

            URI location = uriInfo.getAbsolutePathBuilder()
                    .path(sessionJeu.getSessionCode()).build();
            return Response.created(location).entity(etatSalle(sessionJeu)).build();
        } catch (IllegalArgumentException e) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity(Map.of("erreur", Reponses.msgErreur(e, "erreur"))).build();
        }
    }

    // Consultation et lobby —

    @GET
    @Path("/mine")
    public Response maSalle() {
        User user = utilisateurConnecte();
        if (user == null) return Reponses.nonAutorise();
        return salleService.getGameSessionDAO().findActiveSessionByPlayer(user.getId())
                .map(s -> Response.ok(etatSalle(s)).build())
                .orElseGet(() -> Response.status(Response.Status.NOT_FOUND)
                        .entity(Map.of("erreur", "no_active_room")).build());
    }

    // Récupère la salle
    @GET
    @Path("/{code}")
    public Response obtenirSalle(@PathParam("code") String code) {
        Long userId = session.getIdUtilisateur();
        return salleService.getGameSessionDAO().findBySessionCode(code.toUpperCase().trim())
                .map(s -> {
                    if (userId != null && estJoueurDeLaSalle(s, userId)) {
                        return Response.ok(etatSalle(s)).build();
                    }
                    return Response.ok(apercuSalle(s)).build();
                })
                .orElseGet(() -> Response.status(Response.Status.NOT_FOUND)
                        .entity(Map.of("erreur", "not_found")).build());
    }

    // État de la salle
    @GET
    @Path("/{code}/state")
    public Response etat(@PathParam("code") String code) {
        Long userId = session.getIdUtilisateur();
        return salleService.getGameSessionDAO().findBySessionCode(code.toUpperCase().trim())
                .map(s -> {
                    if (userId == null || !estJoueurDeLaSalle(s, userId)) {
                        return Response.status(Response.Status.FORBIDDEN)
                                .entity(Map.of("erreur", "non_membre")).build();
                    }
            // Filet de sécurité des minuteurs, selon le jeu
                    if (s.getGameType() == GameSession.GameType.ESCAPE_ROOM) {
                        salleEvasionService.verifierEtAvancer(s.getId());
                    } else {
                        moteurPhase.verifierEtAvancer(s.getId());
                    }
                    GameSession frais = salleService.getGameSessionDAO()
                            .findBySessionCode(code.toUpperCase().trim()).orElse(s);
                    Map<String, Object> etat = etatSalle(frais);
            // Escape Room: énigmes + indices du joueur connecté
                    if (frais.getGameType() == GameSession.GameType.ESCAPE_ROOM
                            && frais.getStatus() == GameSession.SessionStatus.RUNNING) {
                        etat.put("puzzles", salleEvasionService.puzzlesJson(frais, userId));
                    }
                    return Response.ok(etat).build();
                })
                .orElseGet(() -> Response.status(Response.Status.NOT_FOUND)
                        .entity(Map.of("erreur", "not_found")).build());
    }

    // Rejoint la salle
    @POST
    @Path("/{code}/players")
    public Response rejoindreSalle(@PathParam("code") String code) {
        User user = utilisateurConnecte();
        if (user == null) return Reponses.nonAutorise();

        try {
            GameSession sessionJeu = salleService.rejoindreSalle(code, user.getId());
            if (jeuBloque(user, sessionJeu.getGameType())) {
                salleService.quitterSalle(sessionJeu.getId(), user.getId());
                return Response.status(Response.Status.FORBIDDEN)
                        .entity(Map.of("erreur", "jeu_bloque_par_admin")).build();
            }
            return Response.ok(etatSalle(sessionJeu)).build();
        } catch (IllegalArgumentException e) {
            return Response.status(Response.Status.NOT_FOUND)
                    .entity(Map.of("erreur", Reponses.msgErreur(e, "erreur"))).build();
        } catch (IllegalStateException e) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity(Map.of("erreur", Reponses.msgErreur(e, "erreur"))).build();
        }
    }

    // Quitte la salle
    @DELETE
    @Path("/{code}/players/me")
    public Response quitterSalle(@PathParam("code") String code) {
        User user = utilisateurConnecte();
        if (user == null) return Reponses.nonAutorise();

        return salleService.getGameSessionDAO().findBySessionCode(code.toUpperCase().trim())
                .map(s -> {
                    Long ancienHote = s.getCreator() != null ? s.getCreator().getId() : null;
                    salleService.quitterSalle(s.getId(), user.getId());
                    String codeNorm = s.getSessionCode();
                    SalleWebSocket.diffuser(codeNorm,
                            Map.of("type", "player_left", "userId", user.getId()));
            // Transfert d'hôte éventuel → host_changed
                    Long nouvelHote = salleService.getGameSessionDAO().findBySessionCode(codeNorm)
                            .map(g -> g.getCreator() != null ? g.getCreator().getId() : null)
                            .orElse(null);
                    if (nouvelHote != null && !nouvelHote.equals(ancienHote)) {
                        SalleWebSocket.diffuser(codeNorm, Map.of("type", "host_changed",
                                "hostUserId", nouvelHote));
                    }
                    SalleWebSocket.diffuserEtatSalle(codeNorm);
                    return Response.ok(Map.of("statut", "LEFT")).build();
                })
                .orElseGet(() -> Response.status(Response.Status.NOT_FOUND)
                        .entity(Map.of("erreur", "not_found")).build());
    }

    // Retire un joueur
    @DELETE
    @Path("/{code}/players/{playerId}")
    public Response retirerJoueur(@PathParam("code") String code,
                                  @PathParam("playerId") Long idJoueur) {
        User user = utilisateurConnecte();
        if (user == null) return Reponses.nonAutorise();

        return salleService.getGameSessionDAO().findBySessionCode(code.toUpperCase().trim())
                .map(s -> {
                    if (s.getCreator() == null || !s.getCreator().getId().equals(user.getId())) {
                        return Response.status(Response.Status.FORBIDDEN)
                                .entity(Map.of("erreur", "hote_requis")).build();
                    }
                    if (idJoueur == null) {
                        return Reponses.erreurBadRequest("playerId requis");
                    }
                    salleService.retirerJoueur(s.getId(), idJoueur);
                    String codeNorm = s.getSessionCode();
                    SalleWebSocket.diffuser(codeNorm, Map.of("type", "player_kicked",
                            "userId", idJoueur));
                    SalleWebSocket.retirerVoix(codeNorm, idJoueur);
                    SalleWebSocket.envoyerPrive(idJoueur,
                            Map.of("type", "kicked", "code", codeNorm));
                    SalleWebSocket.diffuserEtatSalle(codeNorm);
                    return Response.ok(Map.of("statut", "KICKED")).build();
                })
                .orElseGet(() -> Response.status(Response.Status.NOT_FOUND)
                        .entity(Map.of("erreur", "not_found")).build());
    }

    // Modifie les réglages
    @PUT
    @Path("/{code}/settings")
    public Response modifierReglages(@PathParam("code") String code, Map<String, Object> donnees) {
        User user = utilisateurConnecte();
        if (user == null) return Reponses.nonAutorise();

        return salleService.getGameSessionDAO().findBySessionCode(code.toUpperCase().trim())
                .map(s -> {
                    if (s.getCreator() == null || !s.getCreator().getId().equals(user.getId())) {
                        return Response.status(Response.Status.FORBIDDEN)
                                .entity(Map.of("erreur", "hote_requis")).build();
                    }
                    if (s.getStatus() != GameSession.SessionStatus.LOBBY) {
                        return Response.status(Response.Status.CONFLICT)
                                .entity(Map.of("erreur", "partie_lancee")).build();
                    }
                    salleService.modifierReglages(s.getId(),
                            Reponses.entier(donnees, "maxPlayers"),
                            Reponses.entier(donnees, "debateSeconds"),
                            Reponses.booleen(donnees, "fillWithBots"));
                    GameSession frais = salleService.getGameSessionDAO().findById(s.getId()).orElse(s);
            // Réglages optionnels
                    Map<String, Object> modif = new HashMap<>();
                    modif.put("type", "settings_changed");
                    modif.put("maxPlayers", frais.getMaxPlayers());
                    modif.put("debateSeconds", frais.getDebateSeconds());
                    modif.put("fillWithBots", frais.getFillWithBots());
                    SalleWebSocket.diffuser(s.getSessionCode(), modif);
                    return Response.ok(etatSalle(frais)).build();
                })
                .orElseGet(() -> Response.status(Response.Status.NOT_FOUND)
                        .entity(Map.of("erreur", "not_found")).build());
    }

    // Invite un joueur
    @POST
    @Path("/{code}/invitations")
    public Response inviterJoueur(@PathParam("code") String code, Map<String, Object> donnees) {
        User user = utilisateurConnecte();
        if (user == null) return Reponses.nonAutorise();

        return salleService.getGameSessionDAO().findBySessionCode(code.toUpperCase().trim())
                .map(s -> {
                    if (s.getCreator() == null || !s.getCreator().getId().equals(user.getId())) {
                        return Response.status(Response.Status.FORBIDDEN)
                                .entity(Map.of("erreur", "hote_requis")).build();
                    }
                    Long idInvite = Reponses.entierLong(donnees, "userId");
                    if (idInvite == null) {
                        return Reponses.erreurBadRequest("userId requis");
                    }
                    try {
                        salleService.inviterJoueur(s.getId(), user.getId(), idInvite);
                // Notification temps réel si l'invité est connecté
                        SalleWebSocket.envoyerPrive(idInvite, Map.of("type", "room_invitation",
                                "code", s.getSessionCode(), "from", user.getId()));
                        return Response.ok(Map.of("statut", "INVITE_ENVOYEE")).build();
                    } catch (IllegalStateException e) {
                        return Response.status(Response.Status.CONFLICT)
                                .entity(Map.of("erreur", Reponses.msgErreur(e, "erreur"))).build();
                    }
                })
                .orElseGet(() -> Response.status(Response.Status.NOT_FOUND)
                        .entity(Map.of("erreur", "not_found")).build());
    }

    // Marque prêt
    @PATCH
    @Path("/{code}/players/me")
    public Response setPret(@PathParam("code") String code, Map<String, Object> donnees) {
        User user = utilisateurConnecte();
        if (user == null) return Reponses.nonAutorise();

        return salleService.getGameSessionDAO().findBySessionCode(code.toUpperCase().trim())
                .map(s -> {
                    salleService.setPret(s.getId(), user.getId(),
                            Boolean.TRUE.equals(donnees.get("ready")));
                    return Response.ok(Map.of("statut", "READY_CHANGED")).build();
                })
                .orElseGet(() -> Response.status(Response.Status.NOT_FOUND)
                        .entity(Map.of("erreur", "not_found")).build());
    }

    // Partie et fin —

    @POST
    @Path("/{code}/matches")
    public Response demarrerPartie(@PathParam("code") String code) {
        User user = utilisateurConnecte();
        if (user == null) return Reponses.nonAutorise();

        return salleService.getGameSessionDAO().findBySessionCode(code.toUpperCase().trim())
                .map(s -> {
                    if (s.getCreator() == null || !s.getCreator().getId().equals(user.getId())) {
                        return Response.status(Response.Status.FORBIDDEN)
                                .entity(Map.of("erreur", "hote_requis")).build();
                    }
                    String motif = salleService.motifRefusDemarrage(s);
                    if (motif != null) {
                        return Response.status(Response.Status.CONFLICT)
                                .entity(Map.of("erreur", motif)).build();
                    }
            // Moteur selon type de jeu
                    GameSession lancee = switch (s.getGameType()) {
                        case TRAITOR -> {
                            GameSession t = jeuTraitreService.demarrerPartie(s.getId());
                            moteurPhase.demarrerPartieTraitre(s.getId());
                            yield t;
                        }
                        case ESCAPE_ROOM -> salleEvasionService.demarrerPartie(s.getId());
                        default -> throw new IllegalStateException("type_non_supporte");
                    };
                    return Response.ok(Map.of("statut", "STARTED", "round", lancee.getCurrentRound())).build();
                })
                .orElseGet(() -> Response.status(Response.Status.NOT_FOUND)
                        .entity(Map.of("erreur", "not_found")).build());
    }

    // Enregistre vote
    @POST
    @Path("/{code}/votes")
    public Response voter(@PathParam("code") String code, Map<String, Object> donnees) {
        User user = utilisateurConnecte();
        if (user == null) return Reponses.nonAutorise();

        Long idSession = Reponses.entierLong(donnees, "sessionId");
        if (idSession == null) {
            return Reponses.erreurBadRequest("sessionId requis");
        }
        try {
            Long idCible = Reponses.entierLong(donnees, "targetPlayerId");
            // Votant depuis la session
            SessionPlayer votant = sessionPlayerDe(idSession, user.getId());
            if (votant == null) {
                return Response.status(Response.Status.FORBIDDEN)
                        .entity(Map.of("erreur", "non_membre")).build();
            }
            boolean voteChange = jeuTraitreService.voteDejaExprime(idSession, votant.getId());
            jeuTraitreService.voter(idSession, votant.getId(), idCible);
            return Response.ok(Map.of("statut", "vote_ack", "changed", voteChange)).build();
        } catch (IllegalStateException e) {
            return Response.status(Response.Status.FORBIDDEN)
                    .entity(Map.of("erreur", Reponses.msgErreur(e, "vote_refuse"))).build();
        } catch (Exception e) {
            return Reponses.erreurBadRequest(Reponses.msgErreur(e, "vote_invalide"));
        }
    }

    // Enquête détective
    @POST
    @Path("/{code}/investigations")
    public Response enquete(@PathParam("code") String code, Map<String, Object> donnees) {
        User user = utilisateurConnecte();
        if (user == null) return Reponses.nonAutorise();

        Long idSession = Reponses.entierLong(donnees, "sessionId");
        Long idCible = Reponses.entierLong(donnees, "targetPlayerId");
        if (idSession == null || idCible == null) {
            return Reponses.erreurBadRequest("sessionId et targetPlayerId requis");
        }
        try {
            // Détective depuis la session
            SessionPlayer detective = sessionPlayerDe(idSession, user.getId());
            if (detective == null) {
                return Response.status(Response.Status.FORBIDDEN)
                        .entity(Map.of("erreur", "non_membre")).build();
            }
            return Response.ok(jeuTraitreService.enquete(idSession, detective.getId(), idCible)).build();
        } catch (IllegalStateException e) {
            return Response.status(Response.Status.FORBIDDEN)
                    .entity(Map.of("erreur", Reponses.msgErreur(e, "enquete_refusee"))).build();
        } catch (Exception e) {
            return Reponses.erreurBadRequest(Reponses.msgErreur(e, "enquete_invalide"));
        }
    }

    // Rejoue la salle
    @POST
    @Path("/{code}/rematches")
    public Response rejouer(@PathParam("code") String code) {
        User user = utilisateurConnecte();
        if (user == null) return Reponses.nonAutorise();

        return salleService.getGameSessionDAO().findBySessionCode(code.toUpperCase().trim())
                .map(s -> {
                    if (!estJoueurDeLaSalle(s, user.getId())) {
                        return Response.status(Response.Status.FORBIDDEN)
                                .entity(Map.of("erreur", "non_membre")).build();
                    }
                    if (s.getGameType() == GameSession.GameType.ESCAPE_ROOM) {
                        salleEvasionService.rejouer(s.getId());
                    } else {
                        jeuTraitreService.rejouer(s.getId());
                    }
                    return Response.ok(Map.of("statut", "LOBBY")).build();
                })
                .orElseGet(() -> Response.status(Response.Status.NOT_FOUND)
                        .entity(Map.of("erreur", "not_found")).build());
    }

    // Endpoints Escape Room

    @POST
    @Path("/{code}/puzzle-solutions")
    public Response resoudreEnigme(@PathParam("code") String code, Map<String, Object> donnees) {
        User user = utilisateurConnecte();
        if (user == null) return Reponses.nonAutorise();

        Long idEnigme = Reponses.entierLong(donnees, "puzzleId");
        if (idEnigme == null) {
            return Reponses.erreurBadRequest("puzzleId requis");
        }
        try {
            // Joueur depuis la session
            return Response.ok(salleEvasionService.soumettreSolution(
                    idEnigme, user.getId(), Reponses.texte(donnees, "solution"))).build();
        } catch (Exception e) {
            return Reponses.erreurBadRequest(Reponses.msgErreur(e, "solution_invalide"));
        }
    }

    // Révèle un indice
    @POST
    @Path("/{code}/clue-reveals")
    public Response revelerIndice(@PathParam("code") String code, Map<String, Object> donnees) {
        User user = utilisateurConnecte();
        if (user == null) return Reponses.nonAutorise();

        Long idEnigme = Reponses.entierLong(donnees, "puzzleId");
        if (idEnigme == null) {
            return Reponses.erreurBadRequest("puzzleId requis");
        }
        try {
            // Le joueur révèle SON indice: userId de la session
            var indice = salleEvasionService.revelerIndice(idEnigme, user.getId());
            // Indice IA non persisté
            Map<String, Object> rep = new HashMap<>();
            rep.put("idIndice", indice.getId());
            rep.put("texte", indice.getClueText());
            rep.put("ia", indice.getId() == null);
            return Response.ok(rep).build();
        } catch (Exception e) {
            return Reponses.erreurBadRequest(Reponses.msgErreur(e, "indice_indisponible"));
        }
    }

    // Helpers

    private User utilisateurConnecte() {
        return session.estConnecte() ? session.getUtilisateur() : null;
    }

    // SessionPlayer de l'utilisateur
    private SessionPlayer sessionPlayerDe(Long idSession, Long userId) {
        return salleService.getGameSessionDAO().findById(idSession)
                .map(s -> s.getPlayers().stream()
                        .filter(p -> p.getPlayer() != null && p.getPlayer().getId().equals(userId))
                        .findFirst().orElse(null))
                .orElse(null);
    }

    // État JSON de la salle
    private Map<String, Object> etatSalle(GameSession s) {
        Map<String, Object> etat = salleService.etatJson(s);
        etat.put("lien", "/join/" + s.getSessionCode());
        return etat;
    }

    // Aperçu de la salle
    private Map<String, Object> apercuSalle(GameSession s) {
        Map<String, Object> a = new HashMap<>();
        a.put("code", s.getSessionCode());
        a.put("game", s.getGameType().name());
        a.put("status", s.getStatus().name());
        a.put("maxPlayers", s.getMaxPlayers());
        a.put("minPlayers", s.getMinPlayers());
        a.put("nbJoueurs", s.getPlayers().stream()
                .filter(p -> p.getStatus() != SessionPlayer.PlayerStatus.LEFT).count());
        a.put("lien", "/join/" + s.getSessionCode());
        return a;
    }

    // Est joueur de la salle
    private boolean estJoueurDeLaSalle(GameSession s, Long idJoueur) {
        return s.getPlayers().stream()
                .anyMatch(p -> p.getPlayer() != null && p.getPlayer().getId().equals(idJoueur));
    }

}

