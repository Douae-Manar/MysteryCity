package com.mysterycity.dao;

import com.mysterycity.entity.DeblocageAdmin;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;

import java.util.List;

@ApplicationScoped
@Transactional
public class DeblocageDAO extends GenericDAO<DeblocageAdmin> {

    public DeblocageDAO() {
        super(DeblocageAdmin.class);
    }

    // Jeu débloqué
    public boolean estDebloque(Long userId, String game) {
        if (userId == null || game == null) return false;
        return !em.createQuery(
                "SELECT d FROM DeblocageAdmin d WHERE d.user.id = :userId AND d.game = :game",
                DeblocageAdmin.class)
                .setParameter("userId", userId)
                .setParameter("game", game)
                .setMaxResults(1)
                .getResultList()
                .isEmpty();
    }

    // Jeux débloqués
    public List<String> jeuxDebloques(Long userId) {
        return em.createQuery(
                "SELECT d.game FROM DeblocageAdmin d WHERE d.user.id = :userId",
                String.class)
                .setParameter("userId", userId)
                .getResultList();
    }

    // Débloque jeu
    public void debloquer(Long userId, com.mysterycity.entity.User user, String game) {
        if (estDebloque(userId, game)) return;
        create(new DeblocageAdmin(user, game));
    }

    // Reverrouille jeu
    public void reverrouiller(Long userId, String game) {
        List<DeblocageAdmin> rows = em.createQuery(
                "SELECT d FROM DeblocageAdmin d WHERE d.user.id = :userId AND d.game = :game",
                DeblocageAdmin.class)
                .setParameter("userId", userId)
                .setParameter("game", game)
                .getResultList();
        rows.forEach(this::delete);
    }
}
