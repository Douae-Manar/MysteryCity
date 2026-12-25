package com.mysterycity.dao;

import com.mysterycity.dto.LeaderboardEntry;
import com.mysterycity.entity.User;
import com.mysterycity.enums.ProgressionStatus;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.ArrayList;
import java.util.List;

/**
 * ============================================================================
 * LeaderboardDAO — Accès aux données du classement (BF14).
 * ============================================================================
 * RESPONSABILITÉ (répartition, section 2.3 — tâche 5 du Membre 1) :
 *   Le Membre 1 gère techniquement cette classe, mais comme elle est
 *   directement dépendante des XP attribués par le Membre 2, je la fournis
 *   COMPLÈTE ici pour que le classement fonctionne dès les premiers tests.
 *
 * Le classement se calcule en UNE seule requête JPQL agrégée sur les
 * utilisateurs, jointe au comptage des étapes terminées (progression).
 *
 * Référence cahier des charges §13 :
 *   « Le classement s'obtient avec une simple requête sur total_xp. »
 * ============================================================================
 */
@ApplicationScoped
public class LeaderboardDAO extends AbstractDAO {

    /**
     * Renvoie les meilleurs joueurs triés par XP décroissants.
     *
     * La requête JPQL :
     *   - calcule le nombre d'étapes terminées via une SOUS-REQUÊTE COUNT
     *     (plus portable qu'un JOIN + GROUP BY sur une collection),
     *   - trie par XP décroissants puis par pseudo croissant (tri stable).
     *
     * @param limit nombre maximum de joueurs à renvoyer
     */
    public List<LeaderboardEntry> findTop(int limit) {
        List<Object[]> rows = em.createQuery(
                "SELECT u.id, u.username, u.totalXp, " +
                "       (SELECT COUNT(p) FROM Progression p " +
                "        WHERE p.user = u " +
                "          AND p.status = :stCompleted) AS stages " +
                "FROM User u " +
                "WHERE u.role = :roleUser AND u.active = true " +
                "ORDER BY u.totalXp DESC, u.username ASC", Object[].class)
                .setParameter("stCompleted", ProgressionStatus.COMPLETED)
                .setParameter("roleUser", User.UserRole.USER)
                .setMaxResults(limit)
                .getResultList();

        List<LeaderboardEntry> out = new ArrayList<>();
        int rank = 1;
        for (Object[] row : rows) {
            Long userId    = (Long)   row[0];
            String username = (String) row[1];
            int totalXp    = (Integer) row[2];
            long stages    = (Long)    row[3];

            LeaderboardEntry e = new LeaderboardEntry(userId, username, totalXp, (int) stages);
            e.setRank(rank++);
            // Niveau calculé selon RG07 (User.getLevel applique la même règle)
            e.setLevel(computeLevel(totalXp));
            out.add(e);
        }
        return out;
    }

    /**
     * Rang (1 = premier) d'un utilisateur dans le classement.
     * @return le rang ou -1 si l'utilisateur n'est pas classé
     */
    public int findRank(Long userId) {
        User u = em.find(User.class, userId);
        if (u == null || u.getRole() != User.UserRole.USER || !Boolean.TRUE.equals(u.getActive())) return -1;
        Long meilleur = em.createQuery(
                "SELECT COUNT(u2) FROM User u2 WHERE u2.role = :role AND u2.active = true AND u2.totalXp > :xp",
                Long.class)
                .setParameter("role", User.UserRole.USER)
                .setParameter("xp", u.getTotalXp())
                .getSingleResult();
        return (int) (meilleur + 1);
    }

    /**
     * Retourne {@code count} joueurs centrés sur le rang de l'utilisateur
     * (avant + après), triés par XP décroissant.
     */
    public List<LeaderboardEntry> findAround(Long userId, int count) {
        int rank = findRank(userId);
        if (rank < 0) return List.of();
        int avant = count / 2;
        int debut = Math.max(0, rank - 1 - avant);
        // Charge assez de lignes pour couvrir la fenêtre demandée
        List<LeaderboardEntry> top = findTop(Math.min(100, debut + count));
        int fin = Math.min(top.size(), debut + count);
        if (debut >= top.size()) return List.of();
        List<LeaderboardEntry> out = new ArrayList<>(top.subList(debut, fin));
        for (int i = 0; i < out.size(); i++) {
            out.get(i).setRank(debut + i + 1);
        }
        return out;
    }

    /**
     * Règle de calcul du niveau — dupliquée ici car on n'a pas d'instance User
     * (requête agrégée). Voir User.getLevel() pour la source de vérité.
     *
     * Idéalement à refactorer dans une classe util LevelUtil partagée.
     */
    private int computeLevel(int totalXp) {
        if (totalXp >= 340) return 5;
        if (totalXp >= 220) return 4;
        if (totalXp >= 120) return 3;
        if (totalXp >= 50)  return 2;
        return 1;
    }
}
