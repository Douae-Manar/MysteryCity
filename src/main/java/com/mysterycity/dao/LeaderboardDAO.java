package com.mysterycity.dao;

import com.mysterycity.model.LeaderboardEntry;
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
                "          AND p.status = com.mysterycity.enums.ProgressionStatus.COMPLETED) AS stages " +
                "FROM User u " +
                "WHERE u.role = com.mysterycity.enums.UserRole.PLAYER " +
                "ORDER BY u.totalXp DESC, u.username ASC", Object[].class)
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
