package com.mysterycity.dao;

import com.mysterycity.entity.DeblocageAdmin;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;

import java.util.List;

/**
 * DAO pour les déblocages manuels accordés par l'admin.
 */
@ApplicationScoped
@Transactional
public class DeblocageDAO extends GenericDAO<DeblocageAdmin> {

    public DeblocageDAO() {
        super(DeblocageAdmin.class);
    }

    /** Vrai si le joueur a un déblocage admin pour cette zone/jeu. */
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

    /** Liste des clés de jeu débloquées par l'admin pour ce joueur. */
    public List<String> jeuxDebloques(Long userId) {
        return em.createQuery(
                "SELECT d.game FROM DeblocageAdmin d WHERE d.user.id = :userId",
                String.class)
                .setParameter("userId", userId)
                .getResultList();
    }

    /** Ajoute un déblocage (idempotent : ignoré si déjà présent). */
    public void debloquer(Long userId, com.mysterycity.entity.User user, String game) {
        if (estDebloque(userId, game)) return;
        create(new DeblocageAdmin(user, game));
    }

    /** Retire un déblocage admin. */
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
