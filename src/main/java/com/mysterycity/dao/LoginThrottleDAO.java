package com.mysterycity.dao;

import com.mysterycity.entity.LoginThrottleEntry;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.LockModeType;
import jakarta.persistence.NoResultException;
import jakarta.persistence.PersistenceException;
import jakarta.persistence.TypedQuery;
import jakarta.transaction.Transactional;

import java.util.Optional;

@ApplicationScoped
@Transactional
public class LoginThrottleDAO extends GenericDAO<LoginThrottleEntry> {

    public LoginThrottleDAO() {
        super(LoginThrottleEntry.class);
    }

    // Requête par clé
    private TypedQuery<LoginThrottleEntry> requeteParCle(String cle) {
        return em.createQuery(
                "SELECT e FROM LoginThrottleEntry e WHERE e.cle = :cle",
                LoginThrottleEntry.class)
                .setParameter("cle", cle);
    }

    // Entrée par clé
    public Optional<LoginThrottleEntry> findByCle(String cle) {
        try {
            return Optional.of(requeteParCle(cle).getSingleResult());
        } catch (NoResultException e) {
            return Optional.empty();
        }
    }

    // Supprime entrées obsolètes
    public int supprimerObsoletes(long seuil) {
        return em.createQuery(
                "DELETE FROM LoginThrottleEntry e WHERE e.maj < :seuil")
                .setParameter("seuil", seuil)
                .executeUpdate();
    }

    // Incrémente échecs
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
            // Crée la ligne au premier échec
            e = new LoginThrottleEntry(cle, maintenant);
            em.persist(e);
            try {
                em.flush();
            } catch (PersistenceException conflit) {
                em.clear();
            }
            e = requeteParCle(cle)
                    .setLockMode(LockModeType.PESSIMISTIC_WRITE)
                    .getSingleResult();
        }

        if (maintenant - e.getDebut() > fenetreMs) {
            // Fenêtre expirée: compteur à zéro
            e.setDebut(maintenant);
            e.setEchecs(0);
            e.setPaliers(0);
        }
        int echecs = e.getEchecs() + 1;
        long bloqueJusqu = e.getBloqueJusqu();
        int paliers = e.getPaliers();
        if (echecs >= seuilEchecs * (paliers + 1)) {
            // Nouveau palier franchi: blocage de plus en plus long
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

