package com.mysterycity.dao;

import com.mysterycity.entity.GameSession;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.LockModeType;
import jakarta.persistence.NoResultException;
import java.util.List;
import java.util.Optional;

/**
 * DAO pour l'entité GameSession.
 * Gère les opérations de persistance pour les sessions de jeu collectives.
 */
@ApplicationScoped
@jakarta.transaction.Transactional
public class GameSessionDAO extends GenericDAO<GameSession> {

    public GameSessionDAO() {
        super(GameSession.class);
    }

    /**
     * Trouve une session par son ID.
     * @param id L'ID de la session
     * @return Optional contenant la session si trouvée
     */
    public Optional<GameSession> findById(Long id) {
        return Optional.ofNullable(em.find(GameSession.class, id));
    }

    /**
     * Trouve une session avec verrou pessimiste — transitions de phases
     * du moteur (TB-04) : une seule transition à la fois.
     * @param id L'ID de la session
     * @return Optional contenant la session verrouillée
     */
    public Optional<GameSession> findByIdForUpdate(Long id) {
        return Optional.ofNullable(em.find(GameSession.class, id, LockModeType.PESSIMISTIC_WRITE));
    }

    /**
     * Trouve une session par son code unique.
     * @param sessionCode Le code de la session
     * @return Optional contenant la session si trouvée
     */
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

    /**
     * Trouve toutes les sessions d'un type spécifique.
     * @param gameType Le type de jeu
     * @return Liste des sessions de ce type
     */
    public List<GameSession> findByType(GameSession.GameType gameType) {
        return em.createNamedQuery("GameSession.findByType", GameSession.class)
                .setParameter("gameType", gameType)
                .getResultList();
    }

    /**
     * Trouve toutes les sessions créées par un utilisateur.
     * @param creatorId L'ID du créateur
     * @return Liste des sessions créées par cet utilisateur
     */
    public List<GameSession> findByCreator(Long creatorId) {
        return em.createNamedQuery("GameSession.findByCreator", GameSession.class)
                .setParameter("creatorId", creatorId)
                .getResultList();
    }

    /**
     * Vérifie si un joueur a participé à une session terminée d'un type de jeu.
     * @param playerId L'ID du joueur (User)
     * @param gameType Le type de jeu
     * @return true si une session COMPLETED/FINISHED existe
     */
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

    /**
     * Trouve les rooms en lobby expirées (créées avant la limite — TB-01, 30 min).
     * @param limite Date limite de création
     * @return Sessions LOBBY/WAITING trop anciennes
     */
    public List<GameSession> findExpiredLobbies(java.time.LocalDateTime limite) {
        return em.createQuery(
                "SELECT gs FROM GameSession gs WHERE gs.status IN ('LOBBY', 'WAITING') " +
                "AND gs.createdAt < :limite", GameSession.class)
                .setParameter("limite", limite)
                .getResultList();
    }

    /**
     * Tous les salons en attente de démarrage (LOBBY/WAITING) — utilisés par
     * le lanceur automatique qui démarre la partie dès que le quota est atteint.
     * @return Sessions LOBBY/WAITING
     */
    public List<GameSession> findLobbiesEnAttente() {
        return em.createQuery(
                "SELECT gs FROM GameSession gs WHERE gs.status IN ('LOBBY', 'WAITING')",
                GameSession.class).getResultList();
    }

    /**
     * Trouve les parties terminées avant la limite (fermeture auto après 10 min — TB-11).
     * @param limite Date limite de fin
     * @return Sessions FINISHED trop anciennes
     */
    public List<GameSession> findFinishedBefore(java.time.LocalDateTime limite) {
        return em.createQuery(
                "SELECT gs FROM GameSession gs WHERE gs.status = 'FINISHED' " +
                "AND gs.endedAt < :limite", GameSession.class)
                .setParameter("limite", limite)
                .getResultList();
    }

    /**
     * Trouve les parties encore RUNNING au démarrage du serveur (TB-10 :
     * une partie interrompue par un redémarrage est annulée).
     * @return Sessions RUNNING/IN_PROGRESS
     */
    public List<GameSession> findRunningSessions() {
        return em.createQuery(
                "SELECT gs FROM GameSession gs WHERE gs.status IN ('RUNNING', 'IN_PROGRESS')",
                GameSession.class).getResultList();
    }

    /**
     * Compte les sessions créées depuis une date (stats admin — BK-20).
     */
    public long countCreatedSince(java.time.LocalDateTime debut) {
        return em.createQuery(
                "SELECT COUNT(gs) FROM GameSession gs WHERE gs.createdAt >= :debut", Long.class)
                .setParameter("debut", debut).getSingleResult();
    }

    /**
     * Compte les parties terminées depuis une date avec un résultat donné
     * (ex. "ESCAPED", "INNOCENTS_WIN", "TRAITORS_WIN").
     */
    public long countResultSince(String gameResult, java.time.LocalDateTime debut) {
        return em.createQuery(
                "SELECT COUNT(gs) FROM GameSession gs WHERE gs.gameResult = :resultat " +
                "AND gs.endedAt >= :debut", Long.class)
                .setParameter("resultat", gameResult)
                .setParameter("debut", debut).getSingleResult();
    }

    /**
     * Sessions TERMINÉES auxquelles le joueur a participé (pas seulement
     * celles qu'il a créées — un joueur peut gagner dans la room d'un autre).
     * @param playerId L'ID du joueur (User)
     * @return Parties FINISHED/COMPLETED avec ce joueur parmi les SessionPlayer
     */
    public List<GameSession> findFinishedByPlayer(Long playerId) {
        return em.createQuery(
                "SELECT DISTINCT gs FROM GameSession gs JOIN gs.players p " +
                "WHERE p.player.id = :playerId " +
                "AND gs.status IN ('FINISHED', 'COMPLETED')", GameSession.class)
                .setParameter("playerId", playerId)
                .getResultList();
    }

    /**
     * Parties terminées aujourd'hui où le joueur a réellement gagné de l'XP
     * (SessionPlayer.xpEarned > 0) — pour la limite quotidienne D.8.
     */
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

    /**
     * Stats par type de jeu : [gameType, totalSessions, sessionsTerminees].
     */
    public List<Object[]> statsParType() {
        return em.createQuery(
                "SELECT gs.gameType, COUNT(gs), " +
                "SUM(CASE WHEN gs.status IN ('FINISHED', 'COMPLETED') THEN 1 ELSE 0 END) " +
                "FROM GameSession gs GROUP BY gs.gameType", Object[].class).getResultList();
    }

    /**
     * Joueurs humains uniques par type de jeu : [gameType, nbJoueursUniques].
     * Les bots (player NULL) et les comptes supprimés ne comptent pas.
     */
    public List<Object[]> joueursUniquesParType() {
        return em.createQuery(
                "SELECT gs.gameType, COUNT(DISTINCT p.player.id) FROM GameSession gs " +
                "JOIN gs.players p WHERE p.player IS NOT NULL AND p.player.active = true " +
                "GROUP BY gs.gameType",
                Object[].class).getResultList();
    }

    /**
     * Trouve une session active pour un joueur spécifique.
     * @param playerId L'ID du joueur
     * @return Optional contenant la session si trouvée
     */
    public Optional<GameSession> findActiveSessionByPlayer(Long playerId) {
        try {
            // Seuls les joueurs encore dans la partie comptent (pas LEFT/REPLACED_BY_BOT)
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
