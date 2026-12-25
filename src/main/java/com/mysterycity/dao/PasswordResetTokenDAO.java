package com.mysterycity.dao;

import com.mysterycity.entity.PasswordResetToken;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;
import java.util.Optional;

/**
 * DAO pour les jetons de réinitialisation de mot de passe.
 */
@ApplicationScoped
@jakarta.transaction.Transactional
public class PasswordResetTokenDAO extends GenericDAO<PasswordResetToken> {

    public PasswordResetTokenDAO() {
        super(PasswordResetToken.class);
    }

    /** Jeton par son hash SHA-256. */
    public Optional<PasswordResetToken> findByTokenHash(String tokenHash) {
        try {
            return Optional.of(em.createQuery(
                    "SELECT t FROM PasswordResetToken t WHERE t.tokenHash = :h",
                    PasswordResetToken.class)
                    .setParameter("h", tokenHash).getSingleResult());
        } catch (jakarta.persistence.NoResultException e) {
            return Optional.empty();
        }
    }

    /** Invalide tous les jetons encore actifs d'un utilisateur
     *  (un seul lien de reset valide à la fois). */
    public void invaliderJetonsUtilisateur(Long userId) {
        List<PasswordResetToken> jetons = em.createQuery(
                "SELECT t FROM PasswordResetToken t WHERE t.user.id = :uid AND t.used = false",
                PasswordResetToken.class)
                .setParameter("uid", userId).getResultList();
        jetons.forEach(t -> { t.setUsed(true); update(t); });
    }
}
