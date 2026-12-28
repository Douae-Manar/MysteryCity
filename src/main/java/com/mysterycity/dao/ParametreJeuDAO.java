package com.mysterycity.dao;

import com.mysterycity.entity.ParametreJeu;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.Optional;

@ApplicationScoped
@jakarta.transaction.Transactional
public class ParametreJeuDAO extends GenericDAO<ParametreJeu> {

    public ParametreJeuDAO() {
        super(ParametreJeu.class);
    }

    // Paramètre par clé
    private Optional<ParametreJeu> findByCle(String cle) {
        try {
            return Optional.of(em.createQuery(
                    "SELECT p FROM ParametreJeu p WHERE p.cle = :cle", ParametreJeu.class)
                    .setParameter("cle", cle).getSingleResult());
        } catch (jakarta.persistence.NoResultException e) {
            return Optional.empty();
        }
    }

    // Lit paramètre
    public long getLong(String cle, long defaut) {
        return findByCle(cle).map(ParametreJeu::getValeur).orElse(defaut);
    }

    // Paramètre existe
    public boolean existe(String cle) {
        return cle != null && findByCle(cle).isPresent();
    }

    // Définit paramètre
    public void definir(String cle, long valeur) {
        ParametreJeu p = findByCle(cle).orElseGet(() -> new ParametreJeu(cle, valeur));
        if (p.getId() == null) {
            create(p);
        } else {
            p.setValeur(valeur);
            update(p);
        }
    }

    // Supprime paramètre
    public void supprimer(String cle) {
        findByCle(cle).ifPresent(em::remove);
    }
}
