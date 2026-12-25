package com.mysterycity.service;

import com.mysterycity.dao.GameSessionDAO;
import com.mysterycity.entity.GameSession;
import jakarta.ejb.Schedule;
import jakarta.ejb.Singleton;
import jakarta.ejb.Startup;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import jakarta.inject.Inject;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * LanceurAutoSalles — démarre automatiquement une salle dès que le nombre
 * de joueurs requis est atteint (pas besoin que l'hôte clique « Lancer »).
 *
 * @Singleton @Startup : instancié au déploiement (contrairement au CDI
 * lazy). Toutes les 5 secondes, parcourt les salons LOBBY/WAITING.
 *
 * Délai de grâce : quand une salle devient « lançable » (assez de joueurs
 * humains, ou fillWithBots qui complètera au départ), le départ n'a lieu
 * qu'après GRACE_SECONDES — le temps pour l'hôte d'inviter des amis avec
 * le code. Un message est affiché dans le chat.
 */
@Singleton
@Startup
public class LanceurAutoSalles {

    private static final Logger LOG = Logger.getLogger(LanceurAutoSalles.class.getName());

    @Inject
    private GameSessionDAO gameSessionDAO;

    @Inject
    private SalleService salleService;

    @Inject
    private JeuTraitreService jeuTraitreService;

    @Inject
    private MoteurPhaseService moteurPhase;

    @Inject
    private SalleEvasionService salleEvasionService;

    @Inject
    private ReglesJeuService regles;

    // Proxy transactionnel : chaque salon est vérifié dans sa propre JTA
    @Inject
    private LanceurAutoSalles self;

    /** sessionId → timestamp (ms) où la salle est devenue lançable. */
    private final Map<Long, Long> pretDepuis = new ConcurrentHashMap<>();
    /** Sessions pour lesquelles le message « départ imminent » a été envoyé. */
    private final Set<Long> annonceEnvoyee = ConcurrentHashMap.newKeySet();

    /** Passage planifié toutes les 5 secondes. */
    @Schedule(hour = "*", minute = "*", second = "*/5", persistent = false)
    @TransactionAttribute(TransactionAttributeType.NOT_SUPPORTED)
    public void passage() {
        try {
            List<GameSession> salons = gameSessionDAO.findLobbiesEnAttente();
            Set<Long> ids = new HashSet<>();
            for (GameSession s : salons) {
                ids.add(s.getId());
                try {
                    self.traiterSalon(s.getId());
                } catch (Exception e) {
                    LOG.log(Level.WARNING, "Auto-start salon " + s.getId(), e);
                }
            }
            // Nettoyage : salons partis (lancés, expirés, annulés)
            pretDepuis.keySet().retainAll(ids);
            annonceEnvoyee.retainAll(ids);
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Erreur LanceurAutoSalles", e);
        }
    }

    /**
     * Vérifie un salon dans sa transaction : si lançable depuis assez
     * longtemps, démarre la partie (mêmes règles que POST .../start).
     */
    @TransactionAttribute(TransactionAttributeType.REQUIRED)
    public void traiterSalon(Long idSession) {
        GameSession s = gameSessionDAO.findById(idSession).orElse(null);
        if (s == null) {
            pretDepuis.remove(idSession);
            annonceEnvoyee.remove(idSession);
            return;
        }
        if (salleService.motifRefusDemarrage(s) != null) {
            pretDepuis.remove(idSession);
            annonceEnvoyee.remove(idSession);
            return;
        }

        long maintenant = System.currentTimeMillis();
        Long depuis = pretDepuis.get(idSession);
        if (depuis == null) {
            // La salle vient de devenir lançable → annonce + compte à rebours
            pretDepuis.put(idSession, maintenant);
            annonceDepart(s);
            return;
        }
        long graceMs = regles.entier("delai_invites_secondes") * 1000L;
        if (maintenant - depuis < graceMs) return;

        // Verrou pessimiste : l'hôte peut lancer manuellement en même temps
        GameSession verrou = gameSessionDAO.findByIdForUpdate(idSession).orElse(null);
        if (verrou == null || salleService.motifRefusDemarrage(verrou) != null) return;

        switch (verrou.getGameType()) {
            case TRAITOR -> {
                jeuTraitreService.demarrerPartie(verrou.getId());
                moteurPhase.demarrerPartieTraitre(verrou.getId());
            }
            case ESCAPE_ROOM -> salleEvasionService.demarrerPartie(verrou.getId());
            default -> { return; }
        }
        com.mysterycity.websocket.SalleWebSocket.diffuserEtatSalle(
                verrou.getSessionCode());
        pretDepuis.remove(verrou.getId());
        annonceEnvoyee.remove(verrou.getId());
        LOG.info("Salon " + verrou.getSessionCode() + " démarré automatiquement");
    }

    /**
     * Secondes restantes avant le départ automatique d'une salle lançable,
     * ou null si la salle n'est pas en compte à rebours. Utilisé par
     * /etat pour afficher un vrai compte à rebours dans le lobby.
     */
    public Integer secondesRestantesAvantDepart(Long idSession) {
        Long depuis = pretDepuis.get(idSession);
        if (depuis == null) return null;
        long resteMs = regles.entier("delai_invites_secondes") * 1000L
                - (System.currentTimeMillis() - depuis);
        return (int) Math.max(0, Math.ceil(resteMs / 1000.0));
    }

    /** Message « départ dans Xs » dans le chat de la salle (une seule fois). */
    private void annonceDepart(GameSession s) {
        if (!annonceEnvoyee.add(s.getId())) return;
        java.util.Map<String, Object> msg = new java.util.HashMap<>();
        msg.put("type", "chat");
        msg.put("pseudo", "🕹️ SYSTÈME");
        msg.put("text", "⏳ En attente d'invités : les places restantes seront "
                + "remplies par des IA. La partie démarre dans "
                + regles.entier("delai_invites_secondes")
                + "s — partagez le code pour jouer avec vos amis, ou cliquez « Lancer » !");
        msg.put("time", java.time.LocalDateTime.now().toString());
        com.mysterycity.websocket.SalleWebSocket.diffuser(s.getSessionCode(), msg);
    }
}
