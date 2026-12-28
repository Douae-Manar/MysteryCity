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

    // Transaction par salon
    @Inject
    private LanceurAutoSalles self;

    private final Map<Long, Long> pretDepuis = new ConcurrentHashMap<>();
    private final Set<Long> annonceEnvoyee = ConcurrentHashMap.newKeySet();

    // Passage du planificateur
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
            // Nettoie les salons finis
            pretDepuis.keySet().retainAll(ids);
            annonceEnvoyee.retainAll(ids);
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Erreur LanceurAutoSalles", e);
        }
    }

    // Traite un salon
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
            // Annonce le lancement
            pretDepuis.put(idSession, maintenant);
            annonceDepart(s);
            return;
        }
        long graceMs = regles.entier("delai_invites_secondes") * 1000L;
        if (maintenant - depuis < graceMs) return;

        // Verrou anti-concurrence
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

    // Secondes avant départ
    public Integer secondesRestantesAvantDepart(Long idSession) {
        Long depuis = pretDepuis.get(idSession);
        if (depuis == null) return null;
        long resteMs = regles.entier("delai_invites_secondes") * 1000L
                - (System.currentTimeMillis() - depuis);
        return (int) Math.max(0, Math.ceil(resteMs / 1000.0));
    }

    // Annonce le départ
    private void annonceDepart(GameSession s) {
        if (!annonceEnvoyee.add(s.getId())) return;
        java.util.Map<String, Object> msg = new java.util.HashMap<>();
        msg.put("type", "chat");
        msg.put("pseudo", "🕹️ SYSTÈME");
        msg.put("text", "⏳ En attente d'invités : les places restantes seront "
                + "remplies par des IA. La partie démarre dans "
                + regles.entier("delai_invites_secondes")
                + "s — partagez le code pour jouer avec vos amis !");
        msg.put("time", java.time.LocalDateTime.now().toString());
        com.mysterycity.websocket.SalleWebSocket.diffuser(s.getSessionCode(), msg);
    }
}

