package com.mysterycity.dao;

import com.mysterycity.enums.ProgressionStatus;
import com.mysterycity.entity.Challenge;
import com.mysterycity.entity.Progression;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.List;
import java.util.Optional;

/**
 * ============================================================================
 * ProgressionDAO — Accès à l'état d'avancement d'un joueur.
 * ============================================================================
 * RESPONSABILITÉ (document de répartition, section 3.3 — tâche 2) :
 *   - findByUser      : toutes les progressions d'un joueur (pour home.jsp).
 *   - findByUserChallenge : progression d'un joueur sur un défi précis.
 *   - markCompleted    : marque une étape COMPLETED + met à jour bestScore.
 *   - unlockNext       : passe l'étape suivante de LOCKED à AVAILABLE.
 *   - isRewardGiven    : vérifie si les XP ont déjà été attribués (RG06).
 *   - unlockFirst      : débloque la première étape (à l'inscription).
 *
 * IMPORTANT : ce DAO est PRÉCOCE dans la répartition (tâche 2 du Membre 2)
 * car le Membre 1 en a besoin pour afficher les états des étapes dans home.jsp.
 * ============================================================================
 */
@ApplicationScoped
public class ProgressionDAO extends GenericDAO<Progression> {

    public ProgressionDAO() {
        super(Progression.class);
    }

    /**
     * Renvoie toutes les progressions d'un joueur, triées par ordre de la ville.
     * Utilisé par HomeServlet (Membre 1) pour afficher l'état de chaque étape.
     *
     * JOIN FETCH : on charge le Challenge associé en une seule requête (sinon
     * il y aurait N requêtes supplémentaires = N+1 problem, mauvais pour la
     * performance — voir cours Partie 5).
     */
    public List<Progression> findByUser(Long userId) {
        return em.createQuery(
                "SELECT p FROM Progression p " +
                "JOIN FETCH p.challenge " +
                "WHERE p.user.id = :uid " +
                "ORDER BY p.challenge.sortOrder ASC", Progression.class)
                .setParameter("uid", userId)
                .getResultList();
    }

    /**
     * Renvoie la progression d'un joueur sur un défi précis.
     * Si elle n'existe pas, on la crée implicitement (LOCKED) — voir
     * getOrCreate plus bas.
     */
    public Optional<Progression> findByUserChallenge(Long userId, Long challengeId) {
        if (userId == null || challengeId == null) return Optional.empty();
        List<Progression> list = em.createQuery(
                "SELECT p FROM Progression p " +
                "JOIN FETCH p.challenge " +
                "WHERE p.user.id = :uid AND p.challenge.id = :cid",
                Progression.class)
                .setParameter("uid", userId)
                .setParameter("cid", challengeId)
                .setMaxResults(1)
                .getResultList();
        return list.stream().findFirst();
    }

    /**
     * Récupère ou crée la progression d'un joueur sur un défi.
     * Si elle n'existe pas, on crée une ligne avec le statut initial indiqué.
     */
    public Progression getOrCreate(Challenge challenge, com.mysterycity.entity.User user) {
        return getOrCreate(challenge, user, ProgressionStatus.LOCKED);
    }

    public Progression getOrCreate(Challenge challenge, com.mysterycity.entity.User user,
                                   ProgressionStatus initialStatus) {
        return findByUserChallenge(user.getId(), challenge.getId())
                .orElseGet(() -> {
                    Progression p = new Progression(user, challenge);
                    p.setStatus(initialStatus != null ? initialStatus : ProgressionStatus.LOCKED);
                    p.setBestScore(0);
                    p.setRewardGiven(false);
                    em.persist(p);
                    return p;
                });
    }

    /**
     * Marque une étape COMPLETED et met à jour le meilleur score.
     * Méthode appelée DANS la transaction @Transactional du ProgressionService.
     */
    public void markCompleted(Progression p, int bestScore) {
        p.setStatus(ProgressionStatus.COMPLETED);
        // best_score = max(ancien, nouveau)
        if (bestScore > p.getBestScore()) {
            p.setBestScore(bestScore);
        }
    }

    /**
     * Débloque l'étape suivante (passe de LOCKED à AVAILABLE).
     * Ne fait rien si l'étape passée en paramètre n'existe pas.
     */
    public void unlockNext(Challenge current, com.mysterycity.entity.User user) {
        if (current == null) return;

        // Récupère le défi suivant (sortOrder + 1)
        List<Challenge> nextList = em.createQuery(
                "SELECT c FROM Challenge c WHERE c.sortOrder = :i AND c.active = true",
                Challenge.class)
                .setParameter("i", current.getSortOrder() + 1)
                .getResultList();

        if (nextList.isEmpty()) return; // pas d'étape suivante (dernière étape)

        Challenge next = nextList.get(0);
        Progression pNext = getOrCreate(next, user);
        // On passe à AVAILABLE seulement si l'étape n'a pas déjà été terminée
        if (pNext.getStatus() == ProgressionStatus.LOCKED) {
            pNext.setStatus(ProgressionStatus.AVAILABLE);
        }
    }

    /**
     * Débloque la première étape pour un nouvel utilisateur (inscription).
     * Appelé par AuthService (Membre 1) après la création du compte.
     */
    public void unlockFirst(com.mysterycity.entity.User user) {
        List<Challenge> firsts = em.createQuery(
                "SELECT c FROM Challenge c WHERE c.active = true " +
                "ORDER BY c.sortOrder ASC", Challenge.class)
                .setMaxResults(1)
                .getResultList();
        if (!firsts.isEmpty()) {
            Progression p = getOrCreate(firsts.get(0), user);
            // Sécurité : on ne rétrograde JAMAIS un COMPLETED en AVAILABLE.
            if (p.getStatus() == ProgressionStatus.LOCKED) {
                p.setStatus(ProgressionStatus.AVAILABLE);
            }
        }
    }

    /**
     * Vérifie si la récompense XP a déjà été attribuée pour ce défi (RG06).
     * Si oui, le joueur peut rejouer mais ne gagne plus d'XP (RG06, SC07).
     */
    public boolean isRewardGiven(Long userId, Long challengeId) {
        return findByUserChallenge(userId, challengeId)
                .map(Progression::isRewardGiven)
                .orElse(false);
    }

    /**
     * Marque la récompense comme attribuée (reward_given = true).
     * Appelé dans la transaction @Transactional, après l'attribution des XP.
     */
    public void markRewardGiven(Progression p) {
        p.setRewardGiven(true);
    }

    /**
     * Compte le nombre d'étapes COMPLETED pour un joueur.
     * Utilisé pour le classement (LeaderboardDAO) et le tableau de bord.
     */
    public int countCompleted(Long userId) {
        Long n = em.createQuery(
                "SELECT COUNT(p) FROM Progression p " +
                "WHERE p.user.id = :uid AND p.status = :st", Long.class)
                .setParameter("uid", userId)
                .setParameter("st", ProgressionStatus.COMPLETED)
                .getSingleResult();
        return n != null ? n.intValue() : 0;
    }

    /**
     * Progression agrégée d'un LIEU (challenge_id NULL) — distincte des
     * lignes de progression par défi. Sans le filtre, une ligne défi
     * pourrait être retournée à la place de la ligne lieu.
     */
    public Optional<Progression> findByUserAndLocation(Long userId, com.mysterycity.entity.Progression.Location location) {
        List<Progression> list = em.createQuery(
                "SELECT p FROM Progression p WHERE p.user.id = :uid AND p.location = :loc AND p.challenge IS NULL",
                Progression.class)
                .setParameter("uid", userId)
                .setParameter("loc", location)
                .setMaxResults(1)
                .getResultList();
        return list.stream().findFirst();
    }

    public Progression saveOrUpdate(Progression p) {
        if (p.getId() == null) {
            em.persist(p);
        } else {
            p = em.merge(p);
        }
        return p;
    }
}
