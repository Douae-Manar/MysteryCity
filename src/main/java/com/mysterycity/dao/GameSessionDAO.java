package com.mysterycity.dao;

import com.mysterycity.entity.GameSession;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.LockModeType;
import jakarta.persistence.NoResultException;
import java.util.List;
import java.util.Optional;

@ApplicationScoped
@jakarta.transaction.Transactional
public class GameSessionDAO extends GenericDAO<GameSession> {

    public GameSessionDAO() {
        super(GameSession.class);
    }

    // Recherche par ID
    public Optional<GameSession> findById(Long id) {
        return Optional.ofNullable(em.find(GameSession.class, id));
    }

    // Verrouille la session
    public Optional<GameSession> findByIdForUpdate(Long id) {
        return Optional.ofNullable(em.find(GameSession.class, id, LockModeType.PESSIMISTIC_WRITE));
    }

    // Recherche par session code
    public Optional<GameSession> findBySessionCode(String sessionCode) {
        try {
            GameSession session = em.createQuery(
                    "SELECT gs FROM GameSession gs WHERE gs.sessionCode = :sessionCode", GameSession.class)
                    .setParameter("sessionCode", sessionCode)
                    .getSingleResult();
            return Optional.of(session);
        } catch (NoResultException e) {
            return Optional.empty();
        }
    }

    // Recherche par type
    public List<GameSession> findByType(GameSession.GameType gameType) {
        return em.createNamedQuery("GameSession.findByType", GameSession.class)
                .setParameter("gameType", gameType)
                .getResultList();
    }

    // Recherche par créateur
    public List<GameSession> findByCreator(Long creatorId) {
        return em.createNamedQuery("GameSession.findByCreator", GameSession.class)
                .setParameter("creatorId", creatorId)
                .getResultList();
    }

    // Session déjà complétée
    public boolean hasCompletedSession(Long playerId, GameSession.GameType gameType) {
        Long count = em.createQuery(
                "SELECT COUNT(gs) FROM GameSession gs JOIN gs.players p " +
                "WHERE p.player.id = :playerId AND gs.gameType = :gameType " +
                "AND gs.status IN ('COMPLETED', 'FINISHED')", Long.class)
                .setParameter("playerId", playerId)
                .setParameter("gameType", gameType)
                .getSingleResult();
        return count != null && count > 0;
    }

    // Lobbies expirés
    public List<GameSession> findExpiredLobbies(java.time.LocalDateTime limite) {
        return em.createQuery(
                "SELECT gs FROM GameSession gs WHERE gs.status IN ('LOBBY', 'WAITING') " +
                "AND gs.createdAt < :limite", GameSession.class)
                .setParameter("limite", limite)
                .getResultList();
    }

    // Lobbies en attente
    public List<GameSession> findLobbiesEnAttente() {
        return em.createQuery(
                "SELECT gs FROM GameSession gs WHERE gs.status IN ('LOBBY', 'WAITING')",
                GameSession.class).getResultList();
    }

    // Finies avant date
    public List<GameSession> findFinishedBefore(java.time.LocalDateTime limite) {
        return em.createQuery(
                "SELECT gs FROM GameSession gs WHERE gs.status = 'FINISHED' " +
                "AND gs.endedAt < :limite", GameSession.class)
                .setParameter("limite", limite)
                .getResultList();
    }

    // Parties en cours
    public List<GameSession> findRunningSessions() {
        return em.createQuery(
                "SELECT gs FROM GameSession gs WHERE gs.status IN ('RUNNING', 'IN_PROGRESS')",
                GameSession.class).getResultList();
    }

    // Parties créées depuis
    public long countCreatedSince(java.time.LocalDateTime debut) {
        return em.createQuery(
                "SELECT COUNT(gs) FROM GameSession gs WHERE gs.createdAt >= :debut", Long.class)
                .setParameter("debut", debut).getSingleResult();
    }

    // Résultats depuis date
    public long countResultSince(String gameResult, java.time.LocalDateTime debut) {
        return em.createQuery(
                "SELECT COUNT(gs) FROM GameSession gs WHERE gs.gameResult = :resultat " +
                "AND gs.endedAt >= :debut", Long.class)
                .setParameter("resultat", gameResult)
                .setParameter("debut", debut).getSingleResult();
    }

    // Parties finies du joueur
    public List<GameSession> findFinishedByPlayer(Long playerId) {
        return em.createQuery(
                "SELECT DISTINCT gs FROM GameSession gs JOIN gs.players p " +
                "WHERE p.player.id = :playerId " +
                "AND gs.status IN ('FINISHED', 'COMPLETED')", GameSession.class)
                .setParameter("playerId", playerId)
                .getResultList();
    }

    // Sessions XP du jour
    public long countXpSessionsByPlayerSince(Long playerId, java.time.LocalDateTime debut) {
        Long count = em.createQuery(
                "SELECT COUNT(DISTINCT gs) FROM GameSession gs JOIN gs.players p " +
                "WHERE p.player.id = :playerId " +
                "AND p.xpEarned > 0 " +
                "AND gs.status = 'FINISHED' " +
                "AND gs.endedAt >= :debut", Long.class)
                .setParameter("playerId", playerId)
                .setParameter("debut", debut)
                .getSingleResult();
        return count != null ? count : 0;
    }

    // Stats par type de jeu
    public List<Object[]> statsParType() {
        return em.createQuery(
                "SELECT gs.gameType, COUNT(gs), " +
                "SUM(CASE WHEN gs.status IN ('FINISHED', 'COMPLETED') THEN 1 ELSE 0 END) " +
                "FROM GameSession gs GROUP BY gs.gameType", Object[].class).getResultList();
    }

    // Joueurs uniques par type
    public List<Object[]> joueursUniquesParType() {
        return em.createQuery(
                "SELECT gs.gameType, COUNT(DISTINCT p.player.id) FROM GameSession gs " +
                "JOIN gs.players p WHERE p.player IS NOT NULL AND p.player.active = true " +
                "GROUP BY gs.gameType",
                Object[].class).getResultList();
    }

    // Session active du joueur
    public Optional<GameSession> findActiveSessionByPlayer(Long playerId) {
        try {
            // Joueurs encore en partie
            List<GameSession> resultats = em.createQuery(
                    "SELECT gs FROM GameSession gs JOIN gs.players p " +
                    "WHERE p.player.id = :playerId " +
                    "AND p.status IN ('ALIVE', 'EXCLUDED') " +
                    "AND gs.status IN ('LOBBY', 'WAITING', 'RUNNING', 'IN_PROGRESS') " +
                    "ORDER BY gs.createdAt DESC", GameSession.class)
                    .setParameter("playerId", playerId)
                    .setMaxResults(1)
                    .getResultList();
            return resultats.isEmpty() ? Optional.empty() : Optional.of(resultats.get(0));
        } catch (NoResultException e) {
            return Optional.empty();
        }
    }
}

