package com.mysterycity.dao;

import com.mysterycity.entity.BlocageAdmin;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;

import java.util.List;

/**
 * DAO pour les blocages manuels posés par l'admin sur les jeux d'un joueur.
 */
@ApplicationScoped
@Transactional
public class BlocageDAO extends GenericDAO<BlocageAdmin> {

    public BlocageDAO() {
        super(BlocageAdmin.class);
    }

    /** Vrai si le joueur a un blocage admin sur cette zone/jeu. */
    public boolean estBloque(Long userId, String game) {
        if (userId == null || game == null) return false;
        return !em.createQuery(
                "SELECT b FROM BlocageAdmin b WHERE b.user.id = :userId AND b.game = :game",
                BlocageAdmin.class)
                .setParameter("userId", userId)
                .setParameter("game", game)
                .setMaxResults(1)
                .getResultList()
                .isEmpty();
    }

    /** Liste des clés de jeu bloquées par l'admin pour ce joueur. */
    public List<String> jeuxBloques(Long userId) {
        return em.createQuery(
                "SELECT b.game FROM BlocageAdmin b WHERE b.user.id = :userId",
                String.class)
                .setParameter("userId", userId)
                .getResultList();
    }

    /** Ajoute un blocage (idempotent : ignoré si déjà présent). */
    public void bloquer(Long userId, com.mysterycity.entity.User user, String game) {
        if (estBloque(userId, game)) return;
        create(new BlocageAdmin(user, game));
    }

    /** Retire un blocage admin. */
    public void debloquer(Long userId, String game) {
        List<BlocageAdmin> rows = em.createQuery(
                "SELECT b FROM BlocageAdmin b WHERE b.user.id = :userId AND b.game = :game",
                BlocageAdmin.class)
                .setParameter("userId", userId)
                .setParameter("game", game)
                .getResultList();
        rows.forEach(this::delete);
    }
}
