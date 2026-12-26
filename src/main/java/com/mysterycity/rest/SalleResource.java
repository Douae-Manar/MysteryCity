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
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Endpoint REST pour les salles de jeu (Le Traître et Escape Room).
 * Contrat du cahier des charges D.10 : /api/rooms/**.
 * @RequestScoped pour thread-safety (TP REST).
 * Codes HTTP : 200, 201 + Location, 204, 400, 401, 403, 404.
 */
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

    /** Vrai si l'admin a bloqué ce jeu pour le joueur. */
    private boolean jeuBloque(User user, GameSession.GameType type) {
        return type == GameSession.GameType.TRAITOR
                ? blocageDAO.estBloque(user.getId(), "TRAITOR")
                : type == GameSession.GameType.ESCAPE_ROOM
                ? blocageDAO.estBloque(user.getId(), "ESCAPE_ROOM")
                : false;
    }

    // ------------------------------------------------------------------
    // Création de rooms — D.10
    // ------------------------------------------------------------------

    /**
     * POST /api/rooms — Crée une room (mode lien ou avec IA optionnelle).
     * Corps : game, maxPlayers (6-10), debateSeconds (60/90/120), fillWithBots.
     */
    @POST
    public Response creerSalle(Map<String, Object> donnees) {
        User user = utilisateurConnecte();
        if (user == null) return Reponses.nonAutorise();

        String game = texte(donnees, "game");
        Integer maxPlayers = entier(donnees, "maxPlayers");
        if (game == null || maxPlayers == null) {
            return erreurBadRequest("game et maxPlayers requis");
        }
        GameSession.GameType type;
        try {
            type = GameSession.GameType.valueOf(game.toUpperCase());
        } catch (IllegalArgumentException e) {
            return erreurBadRequest("game invalide");
        }
        if (jeuBloque(user, type)) {
            return Response.status(Response.Status.FORBIDDEN)
                    .entity(Map.of("erreur", "jeu_bloque_par_admin")).build();
        }

        try {
            GameSession sessionJeu = salleService.creerSalle(
                    user.getId(), type, maxPlayers,
                    entier(donnees, "debateSeconds"),
                    Boolean.TRUE.equals(donnees.get("fillWithBots")));

            URI location = uriInfo.getAbsolutePathBuilder()
                    .path(sessionJeu.getSessionCode()).build();
            return Response.created(location).entity(etatSalle(sessionJeu)).build();
        } catch (IllegalArgumentException e) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity(Map.of("erreur", msgErreur(e, "erreur"))).build();
        }
    }

    /**
     * POST /api/rooms/ai — Crée une room privée complétée par des IA.
     * Corps : game, totalPlayers (6-10), debateSeconds.
     */
    @POST
    @Path("/ai")
    public Response creerSalleIA(Map<String, Object> donnees) {
        User user = utilisateurConnecte();
        if (user == null) return Reponses.nonAutorise();

        String game = texte(donnees, "game");
        Integer totalPlayers = entier(donnees, "totalPlayers");
        if (game == null || totalPlayers == null) {
            return erreurBadRequest("game et totalPlayers requis");
        }
        GameSession.GameType type;
        try {
            type = GameSession.GameType.valueOf(game.toUpperCase());
        } catch (IllegalArgumentException e) {
            return erreurBadRequest("game invalide");
        }
        if (jeuBloque(user, type)) {
            return Response.status(Response.Status.FORBIDDEN)
                    .entity(Map.of("erreur", "jeu_bloque_par_admin")).build();
        }

        try {
            GameSession sessionJeu = salleService.creerSalleAvecIA(
                    user.getId(), type, totalPlayers,
                    entier(donnees, "debateSeconds"));

            URI location = uriInfo.getAbsolutePathBuilder()
                    .path(sessionJeu.getSessionCode()).build();
            return Response.created(location).entity(etatSalle(sessionJeu)).build();
        } catch (IllegalArgumentException e) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity(Map.of("erreur", msgErreur(e, "erreur"))).build();
        }
    }

    // ------------------------------------------------------------------
    // Consultation et lobby — D.10
    // ------------------------------------------------------------------

    /**
     * GET /api/rooms/mine — Room active du joueur connecté (lobby ou partie en cours).
     * Permet au frontend de restaurer la salle après un refresh sans stocker le code.
     * 404 {"erreur":"no_active_room"} si le joueur n'est dans aucune room.
     */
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

    /**
     * GET /api/rooms/{code} — Statut, nombre de joueurs, maximum (vérification M2-03).
     */
    @GET
    @Path("/{code}")
    public Response obtenirSalle(@PathParam("code") String code) {
        Long userId = session.getIdUtilisateur();
        return salleService.getGameSessionDAO().findBySessionCode(code.toUpperCase().trim())
                .map(s -> {
                    // Membre → état complet ; visiteur (page /join) → aperçu
                    // public sans la liste des joueurs ni les données de jeu.
                    if (userId != null && estJoueurDeLaSalle(s, userId)) {
                        return Response.ok(etatSalle(s)).build();
                    }
                    return Response.ok(apercuSalle(s)).build();
                })
                .orElseGet(() -> Response.status(Response.Status.NOT_FOUND)
                        .entity(Map.of("erreur", "not_found")).build());
    }

    /**
     * GET /api/rooms/{code}/etat — État de la salle pour le polling de secours
     * (TB-04) : vérifie aussi les minuteurs de phase côté serveur.
     */
    @GET
    @Path("/{code}/etat")
    public Response etat(@PathParam("code") String code) {
        Long userId = session.getIdUtilisateur();
        return salleService.getGameSessionDAO().findBySessionCode(code.toUpperCase().trim())
                .map(s -> {
                    // Réservé aux membres : l'état complet contient les énigmes
                    // et déclenche les minuteurs de phase — un non-membre ne
                    // doit ni les lire ni les faire avancer.
                    if (userId == null || !estJoueurDeLaSalle(s, userId)) {
                        return Response.status(Response.Status.FORBIDDEN)
                                .entity(Map.of("erreur", "non_membre")).build();
                    }
                    // Filet de sécurité des minuteurs (TB-04/BK-25), selon le jeu
                    if (s.getGameType() == GameSession.GameType.ESCAPE_ROOM) {
                        salleEvasionService.verifierEtAvancer(s.getId());
                    } else {
                        moteurPhase.verifierEtAvancer(s.getId());
                    }
                    GameSession frais = salleService.getGameSessionDAO()
                            .findBySessionCode(code.toUpperCase().trim()).orElse(s);
                    Map<String, Object> etat = etatSalle(frais);
                    // Escape Room : énigmes + indices du joueur connecté
                    if (frais.getGameType() == GameSession.GameType.ESCAPE_ROOM
                            && frais.getStatus() == GameSession.SessionStatus.RUNNING) {
                        etat.put("puzzles", salleEvasionService.puzzlesJson(frais, userId));
                    }
                    return Response.ok(etat).build();
                })
                .orElseGet(() -> Response.status(Response.Status.NOT_FOUND)
                        .entity(Map.of("erreur", "not_found")).build());
    }

    /**
     * POST /api/rooms/{code}/join — Rejoint une room par code/lien.
     * Erreurs : not_found, expired, started, full, kicked, already_playing.
     */
    @POST
    @Path("/{code}/join")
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
                    .entity(Map.of("erreur", msgErreur(e, "erreur"))).build();
        } catch (IllegalStateException e) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity(Map.of("erreur", msgErreur(e, "erreur"))).build();
        }
    }

    /**
     * POST /api/rooms/{code}/leave — Quitte la room (confirmation).
     */
    @POST
    @Path("/{code}/leave")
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

    /**
     * POST /api/rooms/{code}/kick — L'hôte retire un joueur (playerId = id utilisateur).
     */
    @POST
    @Path("/{code}/kick")
    public Response retirerJoueur(@PathParam("code") String code, Map<String, Object> donnees) {
        User user = utilisateurConnecte();
        if (user == null) return Reponses.nonAutorise();

        return salleService.getGameSessionDAO().findBySessionCode(code.toUpperCase().trim())
                .map(s -> {
                    if (s.getCreator() == null || !s.getCreator().getId().equals(user.getId())) {
                        return Response.status(Response.Status.FORBIDDEN)
                                .entity(Map.of("erreur", "hote_requis")).build();
                    }
                    Long idJoueur = entierLong(donnees, "playerId");
                    if (idJoueur == null) {
                        return erreurBadRequest("playerId requis");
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

    /**
     * PUT /api/rooms/{code}/settings — Réglages modifiables par l'hôte en LOBBY.
     * Corps : maxPlayers, debateSeconds, fillWithBots.
     */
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
                            entier(donnees, "maxPlayers"),
                            entier(donnees, "debateSeconds"),
                            booleen(donnees, "fillWithBots"));
                    GameSession frais = salleService.getGameSessionDAO().findById(s.getId()).orElse(s);
                    // debateSeconds peut être null (Escape Room) : HashMap l'accepte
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

    /**
     * POST /api/rooms/{code}/invite — Invite un joueur par ID utilisateur (hôte).
     */
    @POST
    @Path("/{code}/invite")
    public Response inviterJoueur(@PathParam("code") String code, Map<String, Object> donnees) {
        User user = utilisateurConnecte();
        if (user == null) return Reponses.nonAutorise();

        return salleService.getGameSessionDAO().findBySessionCode(code.toUpperCase().trim())
                .map(s -> {
                    if (s.getCreator() == null || !s.getCreator().getId().equals(user.getId())) {
                        return Response.status(Response.Status.FORBIDDEN)
                                .entity(Map.of("erreur", "hote_requis")).build();
                    }
                    Long idInvite = entierLong(donnees, "userId");
                    if (idInvite == null) {
                        return erreurBadRequest("userId requis");
                    }
                    try {
                        salleService.inviterJoueur(s.getId(), user.getId(), idInvite);
                        // Notification temps réel si l'invité est connecté
                        SalleWebSocket.envoyerPrive(idInvite, Map.of("type", "room_invitation",
                                "code", s.getSessionCode(), "from", user.getId()));
                        return Response.ok(Map.of("statut", "INVITE_ENVOYEE")).build();
                    } catch (IllegalStateException e) {
                        return Response.status(Response.Status.CONFLICT)
                                .entity(Map.of("erreur", msgErreur(e, "erreur"))).build();
                    }
                })
                .orElseGet(() -> Response.status(Response.Status.NOT_FOUND)
                        .entity(Map.of("erreur", "not_found")).build());
    }

    /**
     * POST /api/rooms/{code}/ready — Marque le joueur connecté comme prêt.
     */
    @POST
    @Path("/{code}/ready")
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

    // ------------------------------------------------------------------
    // Partie et fin — D.10
    // ------------------------------------------------------------------

    /**
     * POST /api/rooms/{code}/start — Lance la partie (hôte, conditions D.6).
     */
    @POST
    @Path("/{code}/start")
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
                    // Le moteur dépend du type de jeu : Traître ou Escape Room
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

    /**
     * POST /api/rooms/{code}/vote — Vote dans Le Traître (aussi disponible via WebSocket).
     * Corps : sessionPlayerId (votant), targetPlayerId (null = Passer).
     */
    @POST
    @Path("/{code}/vote")
    public Response voter(@PathParam("code") String code, Map<String, Object> donnees) {
        User user = utilisateurConnecte();
        if (user == null) return Reponses.nonAutorise();

        Long idSession = entierLong(donnees, "sessionId");
        if (idSession == null) {
            return erreurBadRequest("sessionId requis");
        }
        try {
            Long idCible = entierLong(donnees, "targetPlayerId");
            // Le votant est résolu depuis la session (jamais depuis le corps)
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
                    .entity(Map.of("erreur", msgErreur(e, "vote_refuse"))).build();
        } catch (Exception e) {
            return erreurBadRequest(msgErreur(e, "vote_invalide"));
        }
    }

    /**
     * POST /api/rooms/{code}/investigate — Enquête détective (aussi via WebSocket).
     * Corps : sessionId, detectivePlayerId, targetPlayerId.
     */
    @POST
    @Path("/{code}/investigate")
    public Response enquete(@PathParam("code") String code, Map<String, Object> donnees) {
        User user = utilisateurConnecte();
        if (user == null) return Reponses.nonAutorise();

        Long idSession = entierLong(donnees, "sessionId");
        Long idCible = entierLong(donnees, "targetPlayerId");
        if (idSession == null || idCible == null) {
            return erreurBadRequest("sessionId et targetPlayerId requis");
        }
        try {
            // Le détective est résolu depuis la session (jamais depuis le corps)
            SessionPlayer detective = sessionPlayerDe(idSession, user.getId());
            if (detective == null) {
                return Response.status(Response.Status.FORBIDDEN)
                        .entity(Map.of("erreur", "non_membre")).build();
            }
            return Response.ok(jeuTraitreService.enquete(idSession, detective.getId(), idCible)).build();
        } catch (IllegalStateException e) {
            return Response.status(Response.Status.FORBIDDEN)
                    .entity(Map.of("erreur", msgErreur(e, "enquete_refusee"))).build();
        } catch (Exception e) {
            return erreurBadRequest(msgErreur(e, "enquete_invalide"));
        }
    }

    /**
     * POST /api/rooms/{code}/replay — Retour au lobby après la fin (P17 / TR31).
     */
    @POST
    @Path("/{code}/replay")
    public Response rejouer(@PathParam("code") String code) {
        User user = utilisateurConnecte();
        if (user == null) return Reponses.nonAutorise();

        return salleService.getGameSessionDAO().findBySessionCode(code.toUpperCase().trim())
                .map(s -> {
                    if (!estJoueurDeLaSalle(s, user.getId())) {
                        return Response.status(Response.Status.FORBIDDEN)
                                .entity(Map.of("erreur", "non_membre")).build();
                    }
                    // Retour au lobby après la fin : chaque moteur remet
                    // sa session en LOBBY (joueurs réactivés, état purgé).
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

    // ------------------------------------------------------------------
    // Escape Room — BK-13/BK-14 (endpoints REST complémentaires au WebSocket)
    // ------------------------------------------------------------------

    /**
     * POST /api/rooms/{code}/resolve — Soumet une réponse d'énigme Escape Room.
     */
    @POST
    @Path("/{code}/resolve")
    public Response resoudreEnigme(@PathParam("code") String code, Map<String, Object> donnees) {
        User user = utilisateurConnecte();
        if (user == null) return Reponses.nonAutorise();

        Long idEnigme = entierLong(donnees, "puzzleId");
        if (idEnigme == null) {
            return erreurBadRequest("puzzleId requis");
        }
        try {
            // Le joueur agit pour lui-même : userId de la session, pas du corps
            return Response.ok(salleEvasionService.soumettreSolution(
                    idEnigme, user.getId(), texte(donnees, "solution"))).build();
        } catch (Exception e) {
            return erreurBadRequest(msgErreur(e, "solution_invalide"));
        }
    }

    /**
     * POST /api/rooms/{code}/clue — Révèle un indice personnel Escape Room.
     */
    @POST
    @Path("/{code}/clue")
    public Response revelerIndice(@PathParam("code") String code, Map<String, Object> donnees) {
        User user = utilisateurConnecte();
        if (user == null) return Reponses.nonAutorise();

        Long idEnigme = entierLong(donnees, "puzzleId");
        if (idEnigme == null) {
            return erreurBadRequest("puzzleId requis");
        }
        try {
            // Le joueur révèle SON indice : userId de la session
            var indice = salleEvasionService.revelerIndice(idEnigme, user.getId());
            // id null = indice généré par IA (non persisté) → flag ia=true
            Map<String, Object> rep = new HashMap<>();
            rep.put("idIndice", indice.getId());
            rep.put("texte", indice.getClueText());
            rep.put("ia", indice.getId() == null);
            return Response.ok(rep).build();
        } catch (Exception e) {
            return erreurBadRequest(msgErreur(e, "indice_indisponible"));
        }
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    /**
     * Retourne l'utilisateur connecté ou null (401 si absent).
     */
    private User utilisateurConnecte() {
        return session.estConnecte() ? session.getUtilisateur() : null;
    }

    /** SessionPlayer de l'utilisateur dans une session (null si non membre). */
    private SessionPlayer sessionPlayerDe(Long idSession, Long userId) {
        return salleService.getGameSessionDAO().findById(idSession)
                .map(s -> s.getPlayers().stream()
                        .filter(p -> p.getPlayer() != null && p.getPlayer().getId().equals(userId))
                        .findFirst().orElse(null))
                .orElse(null);
    }

    /**
     * État public de la salle pour les réponses REST : builder partagé
     * SalleService.etatJson + le lien d'invitation propre à l'API.
     */
    private Map<String, Object> etatSalle(GameSession s) {
        Map<String, Object> etat = salleService.etatJson(s);
        etat.put("lien", "/join/" + s.getSessionCode());
        return etat;
    }

    /**
     * Vue publique d'une room pour la page /join (non-membre) : uniquement
     * ce qui sert à décider de rejoindre — pas de roster, pseudos ni phases.
     */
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

    private boolean estJoueurDeLaSalle(GameSession s, Long idJoueur) {
        return s.getPlayers().stream()
                .anyMatch(p -> p.getPlayer() != null && p.getPlayer().getId().equals(idJoueur));
    }

    // ------------------------------------------------------------------
    // Extraction sûre du corps JSON (évite les NPE/CCE → 500)
    // ------------------------------------------------------------------

    private String texte(Map<String, Object> d, String cle) {
        Object v = d != null ? d.get(cle) : null;
        return v instanceof String s && !s.isBlank() ? s.trim() : null;
    }

    private Integer entier(Map<String, Object> d, String cle) {
        Object v = d != null ? d.get(cle) : null;
        return v instanceof Number n ? n.intValue() : null;
    }

    private Long entierLong(Map<String, Object> d, String cle) {
        Object v = d != null ? d.get(cle) : null;
        return v instanceof Number n ? n.longValue() : null;
    }

    private Boolean booleen(Map<String, Object> d, String cle) {
        Object v = d != null ? d.get(cle) : null;
        return v instanceof Boolean b ? b : null;
    }

    private Response erreurBadRequest(String message) {
        return Response.status(Response.Status.BAD_REQUEST)
                .entity(Map.of("erreur", message)).build();
    }

    /** Message d'erreur jamais null (Map.of refuse les valeurs null). */
    private static String msgErreur(Exception e, String defaut) {
        return e.getMessage() != null ? e.getMessage() : defaut;
    }
}
