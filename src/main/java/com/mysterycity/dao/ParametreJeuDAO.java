package com.mysterycity.dao;

import com.mysterycity.entity.ParametreJeu;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.Optional;

/**
 * DAO pour les paramètres de jeu (admin).
 */
@ApplicationScoped
@jakarta.transaction.Transactional
public class ParametreJeuDAO extends GenericDAO<ParametreJeu> {

    public ParametreJeuDAO() {
        super(ParametreJeu.class);
    }

    private Optional<ParametreJeu> findByCle(String cle) {
        try {
            return Optional.of(em.createQuery(
                    "SELECT p FROM ParametreJeu p WHERE p.cle = :cle", ParametreJeu.class)
                    .setParameter("cle", cle).getSingleResult());
        } catch (jakarta.persistence.NoResultException e) {
            return Optional.empty();
        }
    }

    /** Valeur entière d'une clé, ou le défaut si absente. */
    public long getLong(String cle, long defaut) {
        return findByCle(cle).map(ParametreJeu::getValeur).orElse(defaut);
    }

    /** Vrai si la clé existe déjà en base. */
    public boolean existe(String cle) {
        return cle != null && findByCle(cle).isPresent();
    }

    /** Crée ou met à jour une clé. */
    public void definir(String cle, long valeur) {
        ParametreJeu p = findByCle(cle).orElseGet(() -> new ParametreJeu(cle, valeur));
        if (p.getId() == null) {
            create(p);
        } else {
            p.setValeur(valeur);
            update(p);
        }
    }

    /** Supprime une clé. */
    public void supprimer(String cle) {
        findByCle(cle).ifPresent(em::remove);
    }
}
