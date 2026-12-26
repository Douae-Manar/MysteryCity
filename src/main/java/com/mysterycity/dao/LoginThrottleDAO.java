package com.mysterycity.dao;

import com.mysterycity.entity.LoginThrottleEntry;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.LockModeType;
import jakarta.persistence.NoResultException;
import jakarta.persistence.PersistenceException;
import jakarta.persistence.TypedQuery;
import jakarta.transaction.Transactional;

import java.util.Optional;

/**
 * DAO pour les compteurs anti brute-force (table login_throttle).
 * findByCleVerrouille utilise un verrou pessimiste : deux échecs
 * simultanés sur la même clé sont sérialisés, pas de perte de comptage.
 */
@ApplicationScoped
@Transactional
public class LoginThrottleDAO extends GenericDAO<LoginThrottleEntry> {

    public LoginThrottleDAO() {
        super(LoginThrottleEntry.class);
    }

    private TypedQuery<LoginThrottleEntry> requeteParCle(String cle) {
        return em.createQuery(
                "SELECT e FROM LoginThrottleEntry e WHERE e.cle = :cle",
                LoginThrottleEntry.class)
                .setParameter("cle", cle);
    }

    /** Lecture simple (pas de verrou) — pour estBloque/secondesRestantes. */
    public Optional<LoginThrottleEntry> findByCle(String cle) {
        try {
            return Optional.of(requeteParCle(cle).getSingleResult());
        } catch (NoResultException e) {
            return Optional.empty();
        }
    }

    /** Supprime les lignes non touchées depuis `seuil` (epoch ms). */
    public int supprimerObsoletes(long seuil) {
        return em.createQuery(
                "DELETE FROM LoginThrottleEntry e WHERE e.maj < :seuil")
                .setParameter("seuil", seuil)
                .executeUpdate();
    }

    /**
     * Enregistre un échec pour `cle` : lit-modifie-écrit de façon atomique.
     * REQUIRES_NEW : la transaction du throttle est indépendante de celle du
     * login appelant — un échec ici ne peut pas empoisonner la transaction
     * métier, et le compteur survit même si le login rollback.
     *
     * Déroulé :
     *   1) find-or-create JPA → garantit la ligne (premier échec sur la clé).
     *   2) SELECT ... FOR UPDATE → sérialise les échecs concurrents sur la clé.
     *   3) Application de la règle métier (fenêtre, paliers, blocage).
     */
    @Transactional(Transactional.TxType.REQUIRES_NEW)
    public void incrementerEchec(String cle, long maintenant,
                                 int seuilEchecs, long fenetreMs,
                                 long blocageBaseMs, long blocageMaxMs) {
        LoginThrottleEntry e = null;
        try {
            e = requeteParCle(cle)
                    .setLockMode(LockModeType.PESSIMISTIC_WRITE)
                    .getSingleResult();
        } catch (NoResultException absent) {
            // Premier échec sur cette clé : on crée la ligne nous-mêmes.
            e = new LoginThrottleEntry(cle, maintenant);
            em.persist(e);
            try {
                em.flush();
            } catch (PersistenceException conflit) {
                // Une transaction concurrente a inséré la ligne entre le
                // SELECT et le flush — on recharge la version gagnante.
                em.clear();
            }
            e = requeteParCle(cle)
                    .setLockMode(LockModeType.PESSIMISTIC_WRITE)
                    .getSingleResult();
        }

        if (maintenant - e.getDebut() > fenetreMs) {
            // Fenêtre expirée : on repart à zéro (le blocage éventuel est conservé)
            e.setDebut(maintenant);
            e.setEchecs(0);
            e.setPaliers(0);
        }
        int echecs = e.getEchecs() + 1;
        long bloqueJusqu = e.getBloqueJusqu();
        int paliers = e.getPaliers();
        if (echecs >= seuilEchecs * (paliers + 1)) {
            // Nouveau palier franchi : blocage de plus en plus long
            paliers++;
            bloqueJusqu = maintenant + Math.min(blocageBaseMs << Math.min(paliers - 1, 4),
                    blocageMaxMs);
        }
        e.setEchecs(echecs);
        e.setPaliers(paliers);
        e.setBloqueJusqu(bloqueJusqu);
        e.setMaj(maintenant);
        em.merge(e);
    }
}
