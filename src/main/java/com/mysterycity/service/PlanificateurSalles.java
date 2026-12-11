package com.mysterycity.service;

import com.mysterycity.dao.GameSessionDAO;
import com.mysterycity.entity.GameSession;
import com.mysterycity.websocket.SalleWebSocket;
import jakarta.annotation.PostConstruct;
import jakarta.ejb.Schedule;
import jakarta.ejb.Singleton;
import jakarta.ejb.Startup;
import jakarta.inject.Inject;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Tâches planifiées serveur — TB-01, TB-10, TB-11.
 * @Singleton @Startup : instancié au déploiement (contrairement au CDI lazy).
 * Toutes les minutes :
 *  - annule les rooms restées plus de 30 min en LOBBY/WAITING ;
 *  - ferme les parties terminées il y a plus de 10 min ;
 *  - au démarrage, annule les parties RUNNING interrompues par un redémarrage.
 * Les transactions sont gérées par le conteneur (CMT) et les DAO @Transactional.
 */
@Singleton
@Startup
public class PlanificateurSalles {

    private static final int DUREE_LOBBY_MINUTES = 30;   // TB-01
    private static final int DUREE_FIN_MINUTES = 10;     // TB-11

    @Inject
    private GameSessionDAO gameSessionDAO;

    @Inject
    private SalleService salleService;

    @Inject
    private ReglesJeuService regles;

    /** Au démarrage : règles admin + annulation des parties interrompues (TB-10). */
    @PostConstruct
    void auDemarrage() {
        regles.chargerSeuilNiveau();
        annulerPartiesInterrompues();
    }

    /** Passage planifié chaque minute — expiration des rooms (TB-01/TB-11). */
    @Schedule(hour = "*", minute = "*", second = "0", persistent = false)
    public void nettoyerRooms() {
        try {
            LocalDateTime maintenant = LocalDateTime.now();
            List<GameSession> lobbies = gameSessionDAO
                    .findExpiredLobbies(maintenant.minusMinutes(DUREE_LOBBY_MINUTES));
            for (GameSession s : lobbies) {
                salleService.expirerSalle(s.getId());
                diffuserFermeture(s);
            }
            List<GameSession> terminees = gameSessionDAO
                    .findFinishedBefore(maintenant.minusMinutes(DUREE_FIN_MINUTES));
            for (GameSession s : terminees) {
                s.setStatus(GameSession.SessionStatus.CANCELLED);
                gameSessionDAO.update(s);
                diffuserFermeture(s);
            }
        } catch (Exception e) {
            // Une erreur ne doit pas interrompre les passages suivants
            System.err.println("PlanificateurSalles : " + e.getMessage());
        }
    }

    /** Passe en CANCELLED toutes les sessions encore RUNNING au boot — TB-10. */
    private void annulerPartiesInterrompues() {
        for (GameSession s : gameSessionDAO.findRunningSessions()) {
            s.setStatus(GameSession.SessionStatus.CANCELLED);
            s.setEndedAt(LocalDateTime.now());
            gameSessionDAO.update(s);
        }
    }

    /** Informe les clients connectés que la room est fermée. */
    private void diffuserFermeture(GameSession s) {
        SalleWebSocket.diffuser(s.getSessionCode(), Map.of("type", "room_closed"));
    }
}
