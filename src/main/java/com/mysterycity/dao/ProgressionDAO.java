package com.mysterycity.dao;

import com.mysterycity.enums.ProgressionStatus;
import com.mysterycity.entity.Challenge;
import com.mysterycity.entity.Progression;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class ProgressionDAO extends GenericDAO<Progression> {

    public ProgressionDAO() {
        super(Progression.class);
    }

    // Recherche par utilisateur
    public List<Progression> findByUser(Long userId) {
        return em.createQuery(
                "SELECT p FROM Progression p " +
                "JOIN FETCH p.challenge " +
                "WHERE p.user.id = :uid " +
                "ORDER BY p.challenge.sortOrder ASC", Progression.class)
                .setParameter("uid", userId)
                .getResultList();
    }

    // Recherche par utilisateur défi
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

    // Récupère ou crée progression
    public Progression getOrCreate(Challenge challenge, com.mysterycity.entity.User user) {
        return getOrCreate(challenge, user, ProgressionStatus.LOCKED);
    }

    // Récupère ou crée progression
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

    // Marque défi réussi
    public void markCompleted(Progression p, int bestScore) {
        p.setStatus(ProgressionStatus.COMPLETED);
        // best_score = max(ancien, nouveau)
        if (bestScore > p.getBestScore()) {
            p.setBestScore(bestScore);
        }
    }

    // Débloque défi suivant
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
        // AVAILABLE si pas déjà terminée
        if (pNext.getStatus() == ProgressionStatus.LOCKED) {
            pNext.setStatus(ProgressionStatus.AVAILABLE);
        }
    }

    // Débloque premier défi
    public void unlockFirst(com.mysterycity.entity.User user) {
        List<Challenge> firsts = em.createQuery(
                "SELECT c FROM Challenge c WHERE c.active = true " +
                "ORDER BY c.sortOrder ASC", Challenge.class)
                .setMaxResults(1)
                .getResultList();
        if (!firsts.isEmpty()) {
            Progression p = getOrCreate(firsts.get(0), user);
            // Jamais de régression COMPLETED
            if (p.getStatus() == ProgressionStatus.LOCKED) {
                p.setStatus(ProgressionStatus.AVAILABLE);
            }
        }
    }

    // Récompense déjà donnée
    public boolean isRewardGiven(Long userId, Long challengeId) {
        return findByUserChallenge(userId, challengeId)
                .map(Progression::isRewardGiven)
                .orElse(false);
    }

    // Marque récompense donnée
    public void markRewardGiven(Progression p) {
        p.setRewardGiven(true);
    }

    // Défis réussis
    public int countCompleted(Long userId) {
        Long n = em.createQuery(
                "SELECT COUNT(p) FROM Progression p " +
                "WHERE p.user.id = :uid AND p.status = :st", Long.class)
                .setParameter("uid", userId)
                .setParameter("st", ProgressionStatus.COMPLETED)
                .getSingleResult();
        return n != null ? n.intValue() : 0;
    }

    // Recherche par utilisateur et lieu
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

    // Sauvegarde progression
    public Progression saveOrUpdate(Progression p) {
        if (p.getId() == null) {
            em.persist(p);
        } else {
            p = em.merge(p);
        }
        return p;
    }
}

