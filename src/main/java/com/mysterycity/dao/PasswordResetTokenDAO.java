package com.mysterycity.dao;

import com.mysterycity.entity.PasswordResetToken;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;
import java.util.Optional;

@ApplicationScoped
@jakarta.transaction.Transactional
public class PasswordResetTokenDAO extends GenericDAO<PasswordResetToken> {

    public PasswordResetTokenDAO() {
        super(PasswordResetToken.class);
    }

    // Jeton par hash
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

    // Invalide jetons utilisateur
    public void invaliderJetonsUtilisateur(Long userId) {
        List<PasswordResetToken> jetons = em.createQuery(
                "SELECT t FROM PasswordResetToken t WHERE t.user.id = :uid AND t.used = false",
                PasswordResetToken.class)
                .setParameter("uid", userId).getResultList();
        jetons.forEach(t -> { t.setUsed(true); update(t); });
    }
}
