package com.mysterycity.websocket;

import com.mysterycity.entity.GameSession;
import com.mysterycity.entity.SessionPlayer;
import com.mysterycity.entity.TraitorRound;
import com.mysterycity.security.WsAuth;
import com.mysterycity.service.JeuTraitreService;
import com.mysterycity.service.MoteurPhaseService;
import com.mysterycity.service.SalleEvasionService;
import com.mysterycity.service.SalleService;
import com.mysterycity.service.UserService;
import jakarta.enterprise.concurrent.ManagedScheduledExecutorService;
import jakarta.inject.Inject;
import jakarta.json.Json;
import jakarta.json.JsonNumber;
import jakarta.json.JsonObject;
import jakarta.json.JsonValue;
import jakarta.json.bind.Jsonb;
import jakarta.json.bind.JsonbBuilder;
import jakarta.websocket.*;
import jakarta.websocket.server.HandshakeRequest;
import jakarta.websocket.server.PathParam;
import jakarta.websocket.server.ServerEndpoint;
import jakarta.websocket.server.ServerEndpointConfig;

import java.util.logging.Level;
import java.util.logging.Logger;
import java.io.StringReader;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * Endpoint WebSocket /ws/rooms/{code} — TB-02.
 * Protocole du cahier des charges D.10 :
 *  Client → serveur : ready, chat, investigate, vote, leave_game,
 *  puzzle_answer, reveal_clue, voice_join, voice_leave, voice_signal
 *  Serveur → client : room_state, player_joined, player_left, ready_changed,
 *  chat, game_started, role_assigned, phase_started, investigation_result,
 *  vote_ack, vote_progress, vote_result, game_ended, error,
 *  voice_state, voice_peer_joined, voice_peer_left, voice_signal
 * Le userId est authentifié par le cookie de session JSESSIONID (WsAuth) :
 * un client ne peut pas usurper un autre joueur via l'URL.
 *
 * AUTH CLUSTER : le userId est lu depuis la session HTTP au handshake
 * (HandshakeRequest.getHttpSession() → attribut "userId"). Avec
 * <distributable/> dans jboss-web.xml et standalone-ha.xml (sessions
 * Infinispan distribuées), l'auth fonctionne sur n'importe quel nœud.
 *
 * CLUSTER : SALLES et les Session WebSocket restent liées au nœud qui a
 * accepté le handshake — c'est physique (la connexion WS appartient au
 * nœud). Toute la logique de jeu (votes Traître, indices IA, timers,
 * historique chat) est en mémoire du nœud : une salle NE PEUT PAS être
 * répartie sur plusieurs nœuds. La solution est l'AFFINITÉ PAR CODE DE
 * SALLE au load balancer : le hash cohérent sur /ws/rooms/{code} envoie
 * toutes les connexions d'une même salle sur le même nœud. Configs prêtes
 * dans deploy/haproxy.cfg et deploy/nginx.conf (backend mc_ws_rooms).
 */
@ServerEndpoint(value = "/ws/rooms/{code}", configurator = SalleWebSocket.Configurateur.class)
public class SalleWebSocket {

    @Inject
    private SalleService salleService;

    @Inject
    private JeuTraitreService jeuTraitreService;

    @Inject
    private SalleEvasionService salleEvasionService;

    @Inject
    private MoteurPhaseService moteurPhaseService;

    @Inject
    private UserService userService;

    @Inject
    private com.mysterycity.dao.ChatMessageDAO chatMessageDAO;

    @jakarta.annotation.Resource
    private ManagedScheduledExecutorService executeur;

    // Executor DÉDIÉ aux réponses IA du chat : le ManagedScheduledExecutorService
    // partagé se sature avec les appels LLM longs (15-60 s : votes IA, chat
    // périodique, timers de phase) et les réponses aux messages humains
    // attendaient des minutes dans la file → silence perçu par les joueurs.
    private static final java.util.concurrent.ScheduledExecutorService EXECUTEUR_CHAT =
            java.util.concurrent.Executors.newScheduledThreadPool(4, r -> {
                Thread t = new Thread(r, "chat-ia-reponse");
                t.setDaemon(true);
                return t;
            });

    private static final Jsonb JSONB = JsonbBuilder.create();
    private static final Logger LOG = Logger.getLogger(SalleWebSocket.class.getName());

    // Dernière instance créée : les services injectés sont des singletons
    // applicatifs, donc n'importe quelle instance peut diffuser l'état.
    private static volatile SalleWebSocket instanceActive;

    @jakarta.annotation.PostConstruct
    void enregistrerInstance() {
        instanceActive = this;
    }

    /** Point d'accès statique pour les resources REST (host_changed, etc.). */
    public static void diffuserEtatSalle(String codeNorm) {
        SalleWebSocket instance = instanceActive;
        if (instance != null) instance.diffuserEtat(codeNorm);
    }

    // code de salle → (session WebSocket → userId)
    private static final Map<String, Map<Session, Long>> SALLES = new ConcurrentHashMap<>();
    // session WebSocket → dernier message chat (rate limit 1 msg / 2 s)
    private static final Map<Session, Long> DERNIER_MESSAGE = new ConcurrentHashMap<>();
    // userId → sessions WebSocket (envois privés : xp_awarded…) — un joueur
    // peut être dans plusieurs rooms : tous ses onglets connectés sont tenus
    private static final Map<Long, Set<Session>> SESSIONS_PAR_JOUEUR = new ConcurrentHashMap<>();
    // "code|userId" → tâche de retrait programmée (grâce 15 s en lobby — D.9)
    private static final Map<String, java.util.concurrent.ScheduledFuture<?>> RETRAITS_EN_ATTENTE =
            new ConcurrentHashMap<>();

    private static final int MAX_CARACTERES_CHAT = 200;
    // Taille max d'une trame entrante : au-delà, on ignore sans parser le JSON.
    // 16 Kio : un SDP offer WebRTC (voice_join/signal) peut dépasser 4 Kio.
    private static final int MAX_TAILLE_MESSAGE = 16384;
    private static final long DELAI_MIN_CHAT_MS = 2000;
    // Anti-flood des signaux WebRTC (candidats ICE en rafale)
    private static final long DELAI_MIN_SIGNAL_VOIX_MS = 50;
    // code de salle → userIds connectés au canal vocal WebRTC P2P
    private static final Map<String, Set<Long>> VOIX_PAR_SALLE = new ConcurrentHashMap<>();
    // session WebSocket → dernier signal vocal relayé (anti-flood)
    private static final Map<Session, Long> DERNIER_SIGNAL_VOIX = new ConcurrentHashMap<>();
    private static final int DELAI_RECONNEXION_IA_SECONDES = 30;
    // code de salle → derniers messages chat (restitués dans room_state après reconnexion)
    private static final Map<String, Deque<Map<String, Object>>> HISTORIQUE_CHAT = new ConcurrentHashMap<>();
    private static final int MAX_HISTORIQUE_CHAT = 50;

    /**
     * Authentifie le handshake : le userId retenu est celui de la session
     * serveur, jamais celui fourni par le client.
     * Voie principale : attribut "userId" de la session HTTP (répliquée
     * en cluster via Infinispan). Fallback : cookie JSESSIONID → map
     * locale WsAuth (mono-instance ou session non résoluble).
     */
    public static class Configurateur extends ServerEndpointConfig.Configurator {
        @Override
        public void modifyHandshake(ServerEndpointConfig config, HandshakeRequest request,
                                    HandshakeResponse response) {
            // Undertow/WildFly : getHttpSession() retourne la HttpSession
            // servlet (request.getSession(false)) — attributs répliqués
            // si l'app est <distributable/> avec caches Infinispan.
            Long userId = WsAuth.userIdDepuisSessionHttp(
                    request.getHttpSession() instanceof jakarta.servlet.http.HttpSession http
                            ? http : null);
            if (userId == null) {
                userId = WsAuth.userIdDepuisHeaders(request.getHeaders());
            }
            if (userId != null) {
                config.getUserProperties().put("userId", userId);
            }
        }
    }

    @OnOpen
    public void onOpen(Session session, EndpointConfig config, @PathParam("code") String code) {
        try {
            String codeNorm = code.toUpperCase().trim();
            Optional<GameSession> opt = salleService.getGameSessionDAO().findBySessionCode(codeNorm);
            if (opt.isEmpty()) {
                session.close(new CloseReason(CloseReason.CloseCodes.VIOLATED_POLICY, "not_found"));
                return;
            }
            GameSession salle = opt.get();

            Long userId = (Long) config.getUserProperties().get("userId");
            if (userId == null) {
                envoyerErreur(session, "non_authentifie");
                session.close(new CloseReason(CloseReason.CloseCodes.VIOLATED_POLICY, "non_authentifie"));
                return;
            }

            // Seuls les joueurs de la room peuvent s'y connecter : sans ce
            // contrôle, n'importe quel compte authentifié pourrait écouter
            // l'état et l'historique chat d'une salle devinée.
            if (trouverJoueur(salle, userId) == null) {
                envoyerErreur(session, "not_player");
                session.close(new CloseReason(CloseReason.CloseCodes.VIOLATED_POLICY, "not_player"));
                return;
            }

            // Même compte dans un autre onglet DE LA MÊME room : la connexion
            // la plus récente est gardée, l'autre reçoit un message clair — D.9
            Map<Session, Long> membres = SALLES.computeIfAbsent(codeNorm, k -> new ConcurrentHashMap<>());
            for (var ancienne : membres.entrySet()) {
                if (ancienne.getValue().equals(userId) && ancienne.getKey() != session
                        && ancienne.getKey().isOpen()) {
                    try {
                        envoyerErreur(ancienne.getKey(), "partie_ouverte_ailleurs");
                        ancienne.getKey().close(new CloseReason(
                                CloseReason.CloseCodes.NORMAL_CLOSURE, "autre_onglet"));
                    } catch (java.io.IOException ignore) { /* session déjà fermée */ }
                }
            }

            // Le joueur revient dans le délai de grâce : annuler le retrait programmé
            String cleRetrait = codeNorm + "|" + userId;
            java.util.concurrent.ScheduledFuture<?> retrait = RETRAITS_EN_ATTENTE.remove(cleRetrait);
            if (retrait != null) retrait.cancel(false);

            membres.put(session, userId);
            SESSIONS_PAR_JOUEUR.computeIfAbsent(userId, k -> ConcurrentHashMap.newKeySet()).add(session);

            envoyerEtatComplet(session, salle, userId);
            diffuser(codeNorm, Map.of("type", "player_joined", "userId", userId));
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Erreur envoi état complet room " + code, e);
        }
    }

    @OnMessage
    public void onMessage(String message, Session session, @PathParam("code") String code) {
        if (message == null || message.length() > MAX_TAILLE_MESSAGE) return;
        try {
            JsonObject json = Json.createReader(new StringReader(message)).readObject();
            String type = json.getString("type", "");
            String codeNorm = code.toUpperCase().trim();
            Long userId = SALLES.getOrDefault(codeNorm, Map.of()).get(session);
            if (userId == null) return;

            GameSession salle = salleService.getGameSessionDAO().findBySessionCode(codeNorm).orElse(null);
            if (salle == null) return;

            SessionPlayer joueur = trouverJoueur(salle, userId);
            if (joueur == null) return;

            switch (type) {
                case "ready" -> gererReady(codeNorm, salle, joueur, json);
                case "chat" -> gererChat(codeNorm, session, salle, joueur, json);
                case "investigate" -> gererInvestigation(session, salle, joueur, json);
                case "vote" -> gererVote(codeNorm, session, salle, joueur, json);
                case "mission_reveal" -> gererMissionReveal(codeNorm, session, salle, joueur);
                case "leave_game" -> gererQuitter(codeNorm, salle, joueur);
                case "puzzle_answer" -> gererPuzzleAnswer(session, salle, userId, json);
                case "reveal_clue" -> gererRevealClue(session, salle, userId, json);
                case "voice_join" -> gererVoiceJoin(codeNorm, session, userId, joueur);
                case "voice_leave" -> gererVoiceLeave(codeNorm, userId);
                case "voice_signal" -> gererVoiceSignal(codeNorm, session, userId, json);
                case "ping" -> { /* heartbeat client : maintient la connexion WS active */ }
                default -> envoyerErreur(session, "message_inconnu");
            }
        } catch (Exception e) {
            // Message mal formé ou action hors phase : tracé pour le debug
            LOG.log(Level.FINE, "Message WS ignoré (room " + code + ")", e);
        }
    }

    @OnClose
    public void onClose(Session session, @PathParam("code") String code) {
        String codeNorm = code.toUpperCase().trim();
        Map<Session, Long> salle = SALLES.get(codeNorm);
        if (salle == null) return;

        Long userId = salle.remove(session);
        DERNIER_MESSAGE.remove(session);
        DERNIER_SIGNAL_VOIX.remove(session);
        if (userId != null) {
            Set<Session> sessionsJoueur = SESSIONS_PAR_JOUEUR.get(userId);
            if (sessionsJoueur != null) {
                sessionsJoueur.remove(session);
                if (sessionsJoueur.isEmpty()) SESSIONS_PAR_JOUEUR.remove(userId);
            }
        }
        if (salle.isEmpty()) {
            SALLES.remove(codeNorm);
            HISTORIQUE_CHAT.remove(codeNorm);
            VOIX_PAR_SALLE.remove(codeNorm);
        } else if (userId != null
                && !salle.values().stream().anyMatch(u -> u.equals(userId))) {
            // Plus aucune session de ce joueur dans la room : il quitte le canal vocal
            retirerVoix(codeNorm, userId);
        }

        if (userId != null) {
            GameSession sessionJeu = salleService.getGameSessionDAO().findBySessionCode(codeNorm).orElse(null);
            boolean enLobby = sessionJeu != null && (sessionJeu.getStatus() == GameSession.SessionStatus.LOBBY
                    || sessionJeu.getStatus() == GameSession.SessionStatus.WAITING);

            if (enLobby) {
                // D.9 : en lobby, le joueur reste affiché 15 s ; sans retour il est retiré
                String cleRetrait = codeNorm + "|" + userId;
                RETRAITS_EN_ATTENTE.put(cleRetrait, executeur.schedule(
                        () -> gererRetraitLobby(codeNorm, userId), 15, TimeUnit.SECONDS));
            } else {
                // En partie : grâce de 30 s puis remplacement par une IA ;
                // player_left n'est diffusé qu'au remplacement (D.9)
                executeur.schedule(() -> gererAbsence(codeNorm, userId),
                        DELAI_RECONNEXION_IA_SECONDES, TimeUnit.SECONDS);
            }
        }
    }

    @OnError
    public void onError(Session session, Throwable error, @PathParam("code") String code) {
        LOG.log(Level.WARNING, "Erreur WebSocket room " + code, error);
    }

    // ------------------------------------------------------------------
    // Messages client → serveur
    // ------------------------------------------------------------------

    /** M1-12 / M2-07 : état Prêt du lobby. */
    private void gererReady(String codeNorm, GameSession salle, SessionPlayer joueur, JsonObject json) {
        if (joueur.getStatus() == SessionPlayer.PlayerStatus.LEFT
                || joueur.getStatus() == SessionPlayer.PlayerStatus.REPLACED_BY_BOT) {
            return; // un joueur parti ne peut plus se déclarer prêt
        }
        boolean pret = json.getBoolean("value", false);
        if (joueur.getPlayer() == null) return; // les IA sont toujours prêtes
        salleService.setPret(salle.getId(), joueur.getPlayer().getId(), pret);
        diffuser(codeNorm, Map.of("type", "ready_changed", "userId",
                joueur.getPlayer().getId(), "ready", pret));
    }

    /** P10 / M2-06 : chat public — 200 car. max, 1 msg / 2 s, texte nettoyé (TB-06). */
    private void gererChat(String codeNorm, Session session, GameSession salle,
                           SessionPlayer joueur, JsonObject json) {
        // m15 : un joueur parti (LEFT) ou remplacé par l'IA ne peut plus
        // chatter — sinon ses messages alimenteraient les votes des IA
        // via noterAccusations. Il reste connecté en spectateur.
        if (joueur.getStatus() == SessionPlayer.PlayerStatus.LEFT
                || joueur.getStatus() == SessionPlayer.PlayerStatus.REPLACED_BY_BOT) {
            envoyerErreur(session, "forbidden_action");
            return;
        }
        // D.7 : un joueur exclu reste spectateur jusqu'à la fin — il a un chat
        // privé réservé aux autres exclus, pendant toutes les phases de la partie.
        if (joueur.getStatus() == SessionPlayer.PlayerStatus.EXCLUDED) {
            gererChatSpectateur(codeNorm, session, salle, joueur, json);
            return;
        }
        // Chat style messagerie : ouvert pendant TOUTE la partie (toutes
        // les phases — enquête, débat, vote, résultats) pour les deux
        // jeux. Les exclus ont leur chat privé de spectateurs (D.7).
        boolean partieEnCours = salle.getStatus() == GameSession.SessionStatus.RUNNING;
        boolean lobby = salle.getStatus() == GameSession.SessionStatus.LOBBY
                || salle.getStatus() == GameSession.SessionStatus.WAITING;
        if (!lobby && !partieEnCours) {
            envoyerErreur(session, "invalid_phase");
            return;
        }

        long maintenant = System.currentTimeMillis();
        Long dernier = DERNIER_MESSAGE.get(session);
        if (dernier != null && maintenant - dernier < DELAI_MIN_CHAT_MS) {
            envoyerErreur(session, "rate_limited");
            return;
        }

        String texte = nettoyerTexte(json.getString("text", ""));
        if (texte.isEmpty()) {
            envoyerErreur(session, "message_invalide");
            return;
        }
        DERNIER_MESSAGE.put(session, maintenant);

        Map<String, Object> msg = new HashMap<>();
        msg.put("type", "chat");
        msg.put("userId", joueur.getPlayer() != null ? joueur.getPlayer().getId() : joueur.getId());
        msg.put("pseudo", joueur.getDisplayName());
        msg.put("text", texte);
        msg.put("time", LocalDateTime.now().toString());
        diffuser(codeNorm, msg);
        // Les mentions de joueurs alimentent la logique de vote des IA (D.5)
        if (salle.getGameType() == GameSession.GameType.TRAITOR) {
            jeuTraitreService.noterAccusations(salle, texte);
            // Si le message vient d'un humain (pas d'un bot), déclencher une réponse bot
            if (!joueur.getIsBot()) {
                planifierReponseBot(codeNorm, salle.getId(), true, texte, joueur.getDisplayName());
            }
        } else if (salle.getGameType() == GameSession.GameType.ESCAPE_ROOM) {
            // Si le message vient d'un humain (pas d'un bot), déclencher une réponse bot
            if (!joueur.getIsBot()) {
                planifierReponseBot(codeNorm, salle.getId(), false, texte, joueur.getDisplayName());
            }
        }
    }

    /**
     * Programme une réponse de bot 2-4 s après un message humain.
     * Le texte et l'auteur du message sont transmis à l'IA : le bot
     * interpellé répond en priorité, sinon un bot réagit au contexte.
     * Utilise l'executor dédié EXECUTEUR_CHAT (isoler des appels IA lents
     * du pool managé) et journalise les erreurs au lieu de les avaler.
     */
    private void planifierReponseBot(String codeNorm, Long idSession, boolean traitre,
                                     String triggerTexte, String triggerPseudo) {
        int delaiSec = 2 + (int) (Math.random() * 3); // 2-4s aléatoire
        EXECUTEUR_CHAT.schedule(() -> {
            try {
                Map<String, Object> reponseBot = traitre
                        ? jeuTraitreService.messageIA(idSession, triggerTexte, triggerPseudo)
                        : salleEvasionService.messageIAEscape(idSession, triggerTexte, triggerPseudo);
                if (reponseBot != null) {
                    diffuser(codeNorm, reponseBot);
                }
            } catch (Exception e) {
                LOG.log(Level.WARNING, "Réponse IA chat impossible (session " + idSession + ")", e);
            }
        }, delaiSec, TimeUnit.SECONDS);
    }

    /**
     * D.7 : chat privé des joueurs exclus (spectateurs) — Traître uniquement,
     * toutes phases de la partie. Le message est rediffusé sous le type
     * "spectator_chat" uniquement aux autres exclus : il n'entre ni dans
     * l'historique public ni dans la logique de vote des IA.
     */
    private void gererChatSpectateur(String codeNorm, Session session, GameSession salle,
                                     SessionPlayer joueur, JsonObject json) {
        if (salle.getGameType() != GameSession.GameType.TRAITOR
                || salle.getStatus() != GameSession.SessionStatus.RUNNING) {
            envoyerErreur(session, "forbidden_action");
            return;
        }
        long maintenant = System.currentTimeMillis();
        Long dernier = DERNIER_MESSAGE.get(session);
        if (dernier != null && maintenant - dernier < DELAI_MIN_CHAT_MS) {
            envoyerErreur(session, "rate_limited");
            return;
        }
        String texte = nettoyerTexte(json.getString("text", ""));
        if (texte.isEmpty()) {
            envoyerErreur(session, "message_invalide");
            return;
        }
        DERNIER_MESSAGE.put(session, maintenant);

        Map<String, Object> msg = new HashMap<>();
        msg.put("type", "spectator_chat");
        msg.put("userId", joueur.getPlayer() != null ? joueur.getPlayer().getId() : joueur.getId());
        msg.put("pseudo", joueur.getDisplayName());
        msg.put("text", texte);
        msg.put("time", LocalDateTime.now().toString());
        diffuserSpectateurs(codeNorm, msg);
    }

    /** Diffuse un message uniquement aux sessions WS des joueurs exclus de la salle. */
    private void diffuserSpectateurs(String codeNorm, Map<String, Object> message) {
        Map<Session, Long> membres = SALLES.get(codeNorm);
        if (membres == null) return;
        Set<Long> exclus = salleService.getGameSessionDAO().findBySessionCode(codeNorm)
                .map(s -> {
                    Set<Long> ids = new HashSet<>();
                    for (SessionPlayer p : s.getPlayers()) {
                        if (p.getStatus() == SessionPlayer.PlayerStatus.EXCLUDED
                                && p.getPlayer() != null) {
                            ids.add(p.getPlayer().getId());
                        }
                    }
                    return ids;
                })
                .orElse(Set.of());
        if (exclus.isEmpty()) return;
        membres.forEach((s, uid) -> {
            if (s.isOpen() && exclus.contains(uid)) envoyer(s, message);
        });
    }

    /** P09 : enquête du détective — réponse privée investigation_result. */
    private void gererInvestigation(Session session, GameSession salle,
                                    SessionPlayer joueur, JsonObject json) {
        try {
            Long idCible = json.getJsonNumber("targetId").longValue();
            Map<String, Object> resultat = jeuTraitreService.enquete(
                    salle.getId(), joueur.getId(), idCible);
            Map<String, Object> reponse = new HashMap<>();
            reponse.put("type", "investigation_result");
            reponse.put("targetId", resultat.get("targetId"));
            reponse.put("isTraitor", resultat.get("isTraitor"));
            reponse.put("investigationsRemaining", resultat.get("investigationsRemaining"));
            envoyer(session, reponse);
        } catch (IllegalStateException e) {
            envoyerErreur(session, e.getMessage());
        } catch (Exception e) {
            envoyerErreur(session, "invalid_phase");
        }
    }

    /** P11 / V-01 à V-05 : vote — vote_ack privé, vote_progress public (sans cibles, TR17). */
    private void gererVote(String codeNorm, Session session, GameSession salle,
                           SessionPlayer joueur, JsonObject json) {
        try {
            Long idCible = json.containsKey("targetId") && !json.isNull("targetId")
                    ? json.getJsonNumber("targetId").longValue() : null;
            // V-04 : un nouveau vote REMPLACE l'ancien — on détecte le
            // changement AVANT pour le signaler au client (reste 1 vote).
            boolean voteChange = jeuTraitreService.voteDejaExprime(salle.getId(), joueur.getId());
            jeuTraitreService.voter(salle.getId(), joueur.getId(), idCible);

            envoyer(session, Map.of("type", "vote_ack",
                    "targetId", idCible != null ? String.valueOf(idCible) : "PASSER",
                    "changed", voteChange));

            TraitorRound round = jeuTraitreService.roundCourant(salle);
            if (round != null) {
                long nbVotes = round.getVotes().size();
                long nbAttendus = salle.getPlayers().stream()
                        .filter(p -> p.getStatus() == SessionPlayer.PlayerStatus.ALIVE).count();
                diffuser(codeNorm, Map.of("type", "vote_progress",
                        "votesReceived", nbVotes, "votesExpected", nbAttendus));
            }
            // Tous les joueurs ont voté → clôture immédiate, sans attendre
            // la fin du minuteur de la phase VOTE.
            moteurPhaseService.cloturerVoteAnticipe(salle.getId());
        } catch (IllegalStateException e) {
            envoyerErreur(session, e.getMessage());
        } catch (Exception e) {
            envoyerErreur(session, "invalid_phase");
        }
    }

    /** Carte du Sceau : le joueur révèle publiquement son objet à toute la salle. */
    private void gererMissionReveal(String codeNorm, Session session, GameSession salle,
                                    SessionPlayer joueur) {
        try {
            Map<String, Object> res = jeuTraitreService.revelerFragment(salle.getId(), joueur.getId());
            diffuser(codeNorm, res);
        } catch (IllegalStateException e) {
            envoyerErreur(session, e.getMessage());
        } catch (Exception e) {
            envoyerErreur(session, "mission_invalide");
        }
    }

    /** D.9 : abandon volontaire — même traitement qu'une absence prolongée. */
    private void gererQuitter(String codeNorm, GameSession salle, SessionPlayer joueur) {
        Long ancienHote = salle.getCreator() != null ? salle.getCreator().getId() : null;
        Long userId = joueur.getPlayer() != null ? joueur.getPlayer().getId() : null;
        if (userId != null) {
            salleService.quitterSalle(salle.getId(), userId);
            retirerVoix(codeNorm, userId);
        }
        jeuTraitreService.verifierHumainsRestants(salle.getId());
        if (userId != null) {
            diffuser(codeNorm, Map.of("type", "player_left", "userId", userId));
        }
        // Transfert d'hôte éventuel → host_changed
        Long nouvelHote = salleService.getGameSessionDAO().findBySessionCode(codeNorm)
                .map(g -> g.getCreator() != null ? g.getCreator().getId() : null).orElse(null);
        if (nouvelHote != null && !nouvelHote.equals(ancienHote)) {
            diffuser(codeNorm, Map.of("type", "host_changed", "hostUserId", nouvelHote));
        }
        diffuserEtat(codeNorm);
    }

    /** D.9 : après 30 s sans reconnexion, l'IA prend la place ; annulation si plus d'humain. */
    private void gererAbsence(String codeNorm, Long userId) {
        GameSession salle = salleService.getGameSessionDAO().findBySessionCode(codeNorm).orElse(null);
        if (salle == null || salle.getStatus() != GameSession.SessionStatus.RUNNING) return;

        SessionPlayer sp = trouverJoueur(salle, userId);
        if (sp != null && sp.getStatus() == SessionPlayer.PlayerStatus.ALIVE && sp.getLeftAt() == null) {
            jeuTraitreService.remplacerParIA(sp.getId());
            jeuTraitreService.verifierHumainsRestants(salle.getId());
            retirerVoix(codeNorm, userId);
            diffuser(codeNorm, Map.of("type", "player_left", "userId", userId));
            diffuserEtat(codeNorm);
        }
    }

    /** D.9 : fin de la grâce lobby (15 s) — le joueur est retiré de la room. */
    private void gererRetraitLobby(String codeNorm, Long userId) {
        RETRAITS_EN_ATTENTE.remove(codeNorm + "|" + userId);
        salleService.getGameSessionDAO().findBySessionCode(codeNorm).ifPresent(salle -> {
            if (salle.getStatus() == GameSession.SessionStatus.LOBBY
                    || salle.getStatus() == GameSession.SessionStatus.WAITING) {
                salleService.quitterSalle(salle.getId(), userId);
                retirerVoix(codeNorm, userId);
                diffuser(codeNorm, Map.of("type", "player_left", "userId", userId));
                diffuserEtat(codeNorm);
            }
        });
    }

    /** Escape Room : soumission d'une réponse d'énigme (puzzle_answer). */
    private void gererPuzzleAnswer(Session session, GameSession salle, Long userId, JsonObject json) {
        try {
            Long puzzleId = json.getJsonNumber("puzzleId").longValue();
            String solution = json.getString("solution", "");
            Map<String, Object> resultat = salleEvasionService.soumettreSolution(puzzleId, userId, solution);
            envoyer(session, resultat);
        } catch (IllegalStateException e) {
            envoyerErreur(session, e.getMessage());
        } catch (Exception e) {
            envoyerErreur(session, "invalid_phase");
        }
    }

    /** Escape Room : révélation de l'indice personnel (reveal_clue). */
    private void gererRevealClue(Session session, GameSession salle, Long userId, JsonObject json) {
        try {
            Long puzzleId = json.getJsonNumber("puzzleId").longValue();
            salleEvasionService.revelerIndice(puzzleId, userId);
        } catch (IllegalStateException e) {
            envoyerErreur(session, e.getMessage());
        } catch (Exception e) {
            envoyerErreur(session, "invalid_phase");
        }
    }

    // ------------------------------------------------------------------
    // Chat vocal WebRTC P2P — le serveur ne fait que le signaling
    // ------------------------------------------------------------------

    /**
     * voice_join : le joueur entre dans le canal vocal de la room.
     * Réservé aux joueurs actifs : un exclu/spectateur qui entendrait le
     * micro des joueurs actifs leakingerait les stratégies (Traître).
     * Idempotent : une reconnexion WS reçoit simplement l'état à jour.
     */
    private void gererVoiceJoin(String codeNorm, Session session, Long userId,
                                SessionPlayer joueur) {
        if (!peutUtiliserVoix(joueur)) {
            envoyerErreur(session, "forbidden_action");
            return;
        }
        Set<Long> voix = VOIX_PAR_SALLE.computeIfAbsent(codeNorm,
                k -> ConcurrentHashMap.newKeySet());
        boolean nouveau = voix.add(userId);
        // État courant pour le nouveau venu (ses pairs potentiels)
        List<Long> pairs = new ArrayList<>(voix);
        pairs.remove(userId);
        envoyer(session, Map.of("type", "voice_state", "peers", pairs));
        if (nouveau) {
            diffuserSaufUser(codeNorm, userId,
                    Map.of("type", "voice_peer_joined", "userId", userId));
        }
    }

    private void gererVoiceLeave(String codeNorm, Long userId) {
        retirerVoix(codeNorm, userId);
    }

    /**
     * voice_signal : relais pur d'un message WebRTC (offer/answer SDP ou
     * candidat ICE) vers UN pair de la room. Le serveur ne lit jamais le
     * contenu : tout le temps réel reste P2P entre navigateurs.
     * Format attendu : {"type":"voice_signal","targetUserId":N,"data":{...}}
     */
    private void gererVoiceSignal(String codeNorm, Session session, Long userId,
                                  JsonObject json) {
        Set<Long> voix = VOIX_PAR_SALLE.get(codeNorm);
        if (voix == null || !voix.contains(userId)) {
            envoyerErreur(session, "forbidden_action");
            return;
        }
        JsonValue cible = json.get("targetUserId");
        JsonValue data = json.get("data");
        if (!(cible instanceof JsonNumber) || data == null
                || data.getValueType() == JsonValue.ValueType.NULL) {
            envoyerErreur(session, "message_invalide");
            return;
        }
        Long targetUserId = ((JsonNumber) cible).longValue();
        if (targetUserId.equals(userId) || !voix.contains(targetUserId)) {
            envoyerErreur(session, "pair_inconnu");
            return;
        }
        // Anti-flood : les candidats ICE partent en rafale, on plafonne
        long maintenant = System.currentTimeMillis();
        Long dernier = DERNIER_SIGNAL_VOIX.get(session);
        if (dernier != null && maintenant - dernier < DELAI_MIN_SIGNAL_VOIX_MS) {
            return;
        }
        DERNIER_SIGNAL_VOIX.put(session, maintenant);

        // Re-sérialisation brute : "data" est un objet JSON arbitraire
        // (SDP, candidat ICE) relayé tel quel au pair.
        String sortant = "{\"type\":\"voice_signal\",\"fromUserId\":" + userId
                + ",\"data\":" + data + "}";
        envoyerPriveRoomJson(codeNorm, targetUserId, sortant);
    }

    /** Un joueur exclu ou parti ne peut ni parler ni être écouté en vocal. */
    private boolean peutUtiliserVoix(SessionPlayer joueur) {
        SessionPlayer.PlayerStatus st = joueur.getStatus();
        return st != SessionPlayer.PlayerStatus.LEFT
                && st != SessionPlayer.PlayerStatus.REPLACED_BY_BOT
                && st != SessionPlayer.PlayerStatus.EXCLUDED;
    }

    /**
     * Retire un utilisateur du canal vocal et prévient les pairs restants.
     * Appelé au close WS, départ/abandon, absence prolongée, retrait lobby
     * et kick REST. Idempotent.
     */
    public static void retirerVoix(String codeNorm, Long userId) {
        Set<Long> voix = VOIX_PAR_SALLE.get(codeNorm);
        if (voix == null || !voix.remove(userId)) return;
        if (voix.isEmpty()) {
            VOIX_PAR_SALLE.remove(codeNorm);
        } else {
            diffuserSaufUser(codeNorm, userId,
                    Map.of("type", "voice_peer_left", "userId", userId));
        }
    }

    /** Diffuse à tous les membres de la room SAUF un utilisateur. */
    private static void diffuserSaufUser(String codeNorm, Long exclu,
                                         Map<String, Object> message) {
        Map<Session, Long> membres = SALLES.get(codeNorm);
        if (membres == null) return;
        String json = JSONB.toJson(message);
        membres.entrySet().stream()
                .filter(e -> !e.getValue().equals(exclu) && e.getKey().isOpen())
                .forEach(e -> envoyerJson(e.getKey(), json));
    }

    /** Variante de {@link #envoyerPriveRoom} qui relaie du JSON brut. */
    private static void envoyerPriveRoomJson(String codeNorm, Long userId, String json) {
        Map<Session, Long> membres = SALLES.get(codeNorm);
        if (membres == null) return;
        membres.entrySet().stream()
                .filter(e -> e.getValue().equals(userId) && e.getKey().isOpen())
                .forEach(e -> envoyerJson(e.getKey(), json));
    }

    // ------------------------------------------------------------------
    // Helpers d'envoi
    // ------------------------------------------------------------------

    /** Retrouve le SessionPlayer d'un utilisateur dans une salle. */
    private SessionPlayer trouverJoueur(GameSession salle, Long userId) {
        return salle.getPlayers().stream()
                .filter(p -> p.getPlayer() != null && p.getPlayer().getId().equals(userId))
                .findFirst().orElse(null);
    }

    /** Nettoie le texte du chat : retire liens et caractères de contrôle — TB-06. */
    private String nettoyerTexte(String texte) {
        if (texte == null) return "";
        // Échappe le HTML AVANT de retirer les URLs : le texte est ré-affiché
        // par le frontend, on neutralise ainsi les balises (<script>, <img>…)
        String propre = texte
                .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;")
                .replaceAll("https?://\\S+", "[lien]")
                .replaceAll("[\\x00-\\x08\\x0B\\x0C\\x0E-\\x1F]", "")
                .trim();
        return propre.length() > MAX_CARACTERES_CHAT ? propre.substring(0, MAX_CARACTERES_CHAT) : propre;
    }

    /**
     * Persiste un message "chat" en BDD (historique survive au restart et
     * au multi-nœuds ; le deque mémoire reste un cache chaud). Appelé depuis
     * le chemin de diffusion statique — une seule fois par message car seuls
     * les nœuds hébergeant la salle passent le garde membres != null.
     * Un échec BDD ne doit jamais casser la diffusion du message.
     */
    private static void persisterMessageChat(String codeNorm, Map<String, Object> message) {
        SalleWebSocket instance = instanceActive;
        if (instance == null || instance.chatMessageDAO == null) return;
        try {
            Object uid = message.get("userId");
            Long userId = uid instanceof Number ? ((Number) uid).longValue() : null;
            String pseudo = String.valueOf(message.getOrDefault("pseudo", "?"));
            String texte = String.valueOf(message.getOrDefault("text", ""));
            instance.chatMessageDAO.create(
                    new com.mysterycity.entity.ChatMessage(codeNorm, userId, pseudo, texte));
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Persistance message chat impossible", e);
        }
    }

    /**
     * Historique chat pour room_state : BDD en priorité (survit au restart),
     * repli sur le cache mémoire si la BDD est indisponible.
     */
    private List<Map<String, Object>> historiqueChat(String codeNorm) {
        try {
            List<com.mysterycity.entity.ChatMessage> enBase =
                    chatMessageDAO.findRecentBySessionCode(codeNorm, MAX_HISTORIQUE_CHAT);
            if (!enBase.isEmpty()) {
                return enBase.stream().map(m -> {
                    Map<String, Object> msg = new HashMap<String, Object>();
                    msg.put("type", "chat");
                    msg.put("userId", m.getUserId());
                    msg.put("pseudo", m.getPseudo());
                    msg.put("text", m.getText());
                    msg.put("time", m.getCreatedAt().toString());
                    return msg;
                }).toList();
            }
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Lecture historique chat impossible", e);
        }
        Deque<Map<String, Object>> memoire = HISTORIQUE_CHAT.get(codeNorm);
        return memoire == null ? List.of() : new ArrayList<>(memoire);
    }

    /**
     * Efface l'historique chat d'une salle (mémoire + BDD). Appelé à la
     * fin de partie : le prochain jeu dans la même salle repart avec un
     * chat vide, sans réafficher les messages de la partie terminée.
     */
    public static void effacerHistoriqueChat(String codeNorm) {
        HISTORIQUE_CHAT.remove(codeNorm);
        try {
            jakarta.enterprise.inject.spi.CDI.current()
                    .select(com.mysterycity.dao.ChatMessageDAO.class)
                    .get()
                    .deleteBySessionCode(codeNorm);
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Purge historique chat impossible", e);
        }
    }

    /** Envoie l'état complet de la salle à une session (room_state). */
    private void envoyerEtatComplet(Session session, GameSession salle, Long userId) {
        // État commun via le builder partagé + "type" + indices Escape du joueur
        Map<String, Object> etat = salleService.etatJson(salle);
        etat.put("type", "room_state");
        // Historique chat : BDD puis cache mémoire (reconnexion / restart)
        List<Map<String, Object>> messages = historiqueChat(salle.getSessionCode());
        if (!messages.isEmpty()) {
            etat.put("messages", messages);
        }

        // Canal vocal : pairs déjà connectés (resync après reconnexion WS)
        Set<Long> voix = VOIX_PAR_SALLE.get(salle.getSessionCode());
        if (voix != null && !voix.isEmpty()) {
            List<Long> pairs = new ArrayList<>(voix);
            pairs.remove(userId);
            if (!pairs.isEmpty()) etat.put("voicePeers", pairs);
        }
        if (salle.getGameType() == GameSession.GameType.ESCAPE_ROOM
                && salle.getStatus() == GameSession.SessionStatus.RUNNING) {
            etat.put("puzzles", salleEvasionService.puzzlesJson(salle, userId));
        }
        // Traître : la liste des alliés est renvoyée en privé dans l'état
        // (reconnexion/refresh) — les innocents ne reçoivent jamais ce champ.
        if (salle.getGameType() == GameSession.GameType.TRAITOR
                && salle.getStatus() == GameSession.SessionStatus.RUNNING) {
            SessionPlayer jp = trouverJoueur(salle, userId);
            if (jp != null && jp.getRole() == SessionPlayer.PlayerRole.TRAITOR) {
                List<Map<String, Object>> allies = salle.getPlayers().stream()
                        .filter(a -> a != jp
                                && a.getStatus() == SessionPlayer.PlayerStatus.ALIVE
                                && a.getRole() == SessionPlayer.PlayerRole.TRAITOR)
                        .map(a -> {
                            Map<String, Object> m = new HashMap<>();
                            m.put("playerId", a.getId());
                            m.put("name", a.getDisplayName());
                            return m;
                        })
                        .toList();
                etat.put("traitorAllies", allies);
            }
        }
        envoyer(session, etat);

        // Reconnexion : la mission secrète est renvoyée en privé (persistée
        // en base — survit au refresh). Jamais aux autres joueurs (RG10).
        SessionPlayer joueur = trouverJoueur(salle, userId);
        if (joueur != null && joueur.getMission() != null
                && salle.getStatus() == GameSession.SessionStatus.RUNNING) {
            Map<String, Object> missionMsg = new HashMap<>();
            missionMsg.put("type", "secret_mission");
            missionMsg.put("text", joueur.getMission());
            if (joueur.getMissionTask() != null) {
                missionMsg.put("task", jeuTraitreService.tachePublique(joueur.getMissionTask()));
            }
            envoyer(session, missionMsg);
        }
    }

    /** Re-diffuse l'état complet de la salle à tous les membres connectés. */
    private void diffuserEtat(String codeNorm) {
        salleService.getGameSessionDAO().findBySessionCode(codeNorm).ifPresent(salle -> {
            Map<Session, Long> membres = SALLES.getOrDefault(codeNorm, Map.of());
            membres.forEach((s, uid) -> {
                if (s.isOpen()) envoyerEtatComplet(s, salle, uid);
            });
        });
    }

    /**
     * Diffuse un message à tous les membres d'une salle (statique : aussi
     * appelé par le moteur de phases et les resources REST).
     * CLUSTER : le message est publié sur le topic JMS wsEvents — chaque
     * nœud le livre à SES sessions locales de la salle (le nœud hôte de la
     * salle est le seul à en avoir, grâce à l'affinité par code au LB).
     * Si le bus est indisponible → livraison locale directe (mono-nœud).
     */
    public static void diffuser(String codeNorm, Map<String, Object> message) {
        diffuserJson(codeNorm, JSONB.toJson(message));
    }

    private static void diffuserJson(String codeNorm, String json) {
        WsEventBus bus = WsEventBus.get();
        if (bus != null) {
            bus.publier("room", codeNorm, json);
        } else {
            diffuserLocal(codeNorm, json);
        }
    }

    /**
     * Livraison LOCALE d'un message de salle : historise le chat puis envoie
     * aux sessions de ce nœud uniquement. Appelé par WsEventBus (émetteur
     * et relais inter-nœuds) — jamais directement par le code métier.
     */
    public static void diffuserLocal(String codeNorm, String json) {
        Map<Session, Long> membres = SALLES.get(codeNorm);
        if (membres == null) return;
        @SuppressWarnings("unchecked")
        Map<String, Object> message = (Map<String, Object>) JSONB.fromJson(json, Map.class);
        // Mémorise les messages chat pour restituer l'historique à la reconnexion.
        // Les cartes révélées (carte_reveal) sont converties en ligne de chat
        // pour survivre au refresh comme les messages normaux.
        String typeMsg = String.valueOf(message.get("type"));
        if ("chat".equals(typeMsg) || "carte_reveal".equals(typeMsg)) {
            Map<String, Object> historiqueMsg = new HashMap<>(message);
            if ("carte_reveal".equals(typeMsg)) {
                Object obj = message.get("objet");
                String nom = obj instanceof Map ? String.valueOf(((Map<?, ?>) obj).get("nom")) : "";
                String emoji = obj instanceof Map ? String.valueOf(((Map<?, ?>) obj).get("emoji")) : "";
                String pseudo = String.valueOf(message.getOrDefault("pseudo", "Joueur"));
                historiqueMsg.put("type", "chat");
                // Le pseudo NE DOIT PAS être « LE TRAÎTRE » : seul un
                // innocent peut révéler sa carte — le traître n'en a pas.
                historiqueMsg.put("pseudo", "🃏 CARTE");
                historiqueMsg.put("text", pseudo + " a révélé la carte : " + emoji + " " + nom);
                historiqueMsg.remove("objet");
                historiqueMsg.remove("playerId");
                historiqueMsg.remove("exclu");
                historiqueMsg.remove("finale");
            }
            Deque<Map<String, Object>> historique = HISTORIQUE_CHAT.computeIfAbsent(
                    codeNorm, k -> new java.util.concurrent.ConcurrentLinkedDeque<>());
            historique.addLast(historiqueMsg);
            while (historique.size() > MAX_HISTORIQUE_CHAT) historique.pollFirst();
            persisterMessageChat(codeNorm, historiqueMsg);
        }
        membres.keySet().stream().filter(Session::isOpen)
                .forEach(s -> envoyerJson(s, json));
    }

    /** Envoie un message JSON à une session via JSON-B. */
    private static void envoyer(Session session, Map<String, Object> message) {
        try {
            session.getAsyncRemote().sendText(JSONB.toJson(message));
        } catch (Exception e) {
            // Session fermée : ignorée
        }
    }

    /** Envoie un message JSON brut à une session. */
    private static void envoyerJson(Session session, String json) {
        try {
            session.getAsyncRemote().sendText(json);
        } catch (Exception e) {
            // Session fermée : ignorée
        }
    }

    /**
     * Envoie un message privé à un utilisateur (toutes ses sessions WS,
     * tous nœuds confondus via le bus JMS). Utilisé par le REST (kick,
     * invitation) qui peut tomber sur un nœud différent de celui qui
     * héberge les connexions du joueur.
     */
    public static void envoyerPrive(Long userId, Map<String, Object> message) {
        String json = JSONB.toJson(message);
        WsEventBus bus = WsEventBus.get();
        if (bus != null) {
            bus.publier("user", String.valueOf(userId), json);
        } else {
            envoyerPriveLocal(userId, json);
        }
    }

    /** Livraison LOCALE d'un message privé (sessions de ce nœud). */
    public static void envoyerPriveLocal(Long userId, String json) {
        Set<Session> sessions = SESSIONS_PAR_JOUEUR.get(userId);
        if (sessions == null) return;
        sessions.stream().filter(Session::isOpen).forEach(s -> envoyerJson(s, json));
    }

    /**
     * Envoie xp_awarded privé avec les totaux à jour — source unique pour
     * le Traître (TB-09) et l'Escape Room (BK-15).
     */
    public static void envoyerXpAwarded(Long userId, int xp) {
        SalleWebSocket instance = instanceActive;
        if (instance == null) return;
        instance.userService.getUserById(userId).ifPresent(u -> {
            Map<String, Object> msg = new HashMap<>();
            msg.put("type", "xp_awarded");
            msg.put("xp", xp);
            msg.put("totalXp", u.getTotalXp());
            msg.put("level", u.getLevel());
            envoyerPrive(userId, msg);
        });
    }

    /** Envoie un message privé à un utilisateur DANS une room précise. */
    public static void envoyerPriveRoom(String codeNorm, Long userId, Map<String, Object> message) {
        Map<Session, Long> membres = SALLES.get(codeNorm);
        if (membres == null) return;
        membres.entrySet().stream()
                .filter(e -> e.getValue().equals(userId) && e.getKey().isOpen())
                .forEach(e -> envoyer(e.getKey(), message));
    }

    private void envoyerErreur(Session session, String code) {
        envoyer(session, Map.of("type", "error", "code", code));
    }
}
