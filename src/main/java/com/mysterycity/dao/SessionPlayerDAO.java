package com.mysterycity.dao;

import com.mysterycity.entity.GameSession;
import com.mysterycity.entity.SessionPlayer;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.NoResultException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * DAO pour SessionPlayer.
 */
@ApplicationScoped
@jakarta.transaction.Transactional
public class SessionPlayerDAO extends GenericDAO<SessionPlayer> {

    public SessionPlayerDAO() {
        super(SessionPlayer.class);
    }

    /**
     * Trouve le SessionPlayer d'un utilisateur dans une session donnée.
     * @param sessionId ID de la session
     * @param playerId ID de l'utilisateur
     * @return Optional contenant le SessionPlayer
     */
    public Optional<SessionPlayer> findBySessionAndPlayer(Long sessionId, Long playerId) {
        try {
            SessionPlayer sp = em.createQuery(
                    "SELECT sp FROM SessionPlayer sp WHERE sp.gameSession.id = :sessionId " +
                    "AND sp.player.id = :playerId", SessionPlayer.class)
                    .setParameter("sessionId", sessionId)
                    .setParameter("playerId", playerId)
                    .getSingleResult();
            return Optional.of(sp);
        } catch (NoResultException e) {
            return Optional.empty();
        }
    }

    /**
     * Retourne les joueurs d'une session.
     * @param sessionId ID de la session
     * @return Liste des SessionPlayer
     */
    public List<SessionPlayer> findBySession(Long sessionId) {
        return em.createQuery(
                "SELECT sp FROM SessionPlayer sp WHERE sp.gameSession.id = :sessionId", SessionPlayer.class)
                .setParameter("sessionId", sessionId)
                .getResultList();
    }

    /**
     * Date de la dernière attribution d'un rôle à un joueur dans une partie
     * du Traître (hors session en cours). Sert à la rotation équitable :
     * un joueur ne retombe pas toujours sur le même rôle.
     */
    public Optional<LocalDateTime> findDerniereAttributionRole(Long userId,
            SessionPlayer.PlayerRole role, Long sessionIdExclue) {
        try {
            return Optional.of(em.createQuery(
                    "SELECT gs.startedAt FROM SessionPlayer sp JOIN sp.gameSession gs "
                            + "WHERE sp.player.id = :userId AND sp.role = :role "
                            + "AND gs.gameType = :type AND gs.id <> :sessionId "
                            + "AND gs.startedAt IS NOT NULL "
                            + "ORDER BY gs.startedAt DESC", LocalDateTime.class)
                    .setParameter("userId", userId)
                    .setParameter("role", role)
                    .setParameter("type", GameSession.GameType.TRAITOR)
                    .setParameter("sessionId", sessionIdExclue)
                    .setMaxResults(1)
                    .getSingleResult());
        } catch (NoResultException e) {
            return Optional.empty();
        }
    }
}
