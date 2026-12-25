package com.mysterycity.dao;

import com.mysterycity.entity.ChatMessage;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/**
 * Accès aux messages de chat persistés des salles.
 * Lu à la reconnexion (room_state) ; écrit à chaque diffusion "chat".
 */
@ApplicationScoped
@Transactional
public class ChatMessageDAO extends GenericDAO<ChatMessage> {

    public ChatMessageDAO() {
        super(ChatMessage.class);
    }

    /**
     * Derniers messages d'une salle, du plus ancien au plus récent.
     */
    public List<ChatMessage> findRecentBySessionCode(String sessionCode, int limit) {
        List<ChatMessage> msgs = em.createQuery(
                "SELECT m FROM ChatMessage m WHERE m.sessionCode = :code " +
                "ORDER BY m.id DESC", ChatMessage.class)
                .setParameter("code", sessionCode)
                .setMaxResults(limit)
                .getResultList();
        Collections.reverse(msgs);
        return msgs;
    }

    /**
     * Efface tout l'historique d'une salle (fin de partie : le chat
     * de la partie terminée ne doit pas réapparaître au prochain jeu).
     * @return nombre de lignes supprimées
     */
    @Transactional
    public int deleteBySessionCode(String sessionCode) {
        return em.createQuery(
                "DELETE FROM ChatMessage m WHERE m.sessionCode = :code")
                .setParameter("code", sessionCode)
                .executeUpdate();
    }

    /**
     * Supprime les messages plus vieux que la limite (rétention).
     * @return nombre de lignes supprimées
     */
    public int purgeOlderThan(LocalDateTime limite) {
        return em.createQuery(
                "DELETE FROM ChatMessage m WHERE m.createdAt < :limite")
                .setParameter("limite", limite)
                .executeUpdate();
    }
}
