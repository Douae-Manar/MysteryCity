package com.mysterycity.dao;

import com.mysterycity.entity.ChatMessage;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

@ApplicationScoped
@Transactional
public class ChatMessageDAO extends GenericDAO<ChatMessage> {

    public ChatMessageDAO() {
        super(ChatMessage.class);
    }

    // Messages récents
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

    // Efface messages de la salle
    @Transactional
    public int deleteBySessionCode(String sessionCode) {
        return em.createQuery(
                "DELETE FROM ChatMessage m WHERE m.sessionCode = :code")
                .setParameter("code", sessionCode)
                .executeUpdate();
    }

    // Purge messages anciens
    public int purgeOlderThan(LocalDateTime limite) {
        return em.createQuery(
                "DELETE FROM ChatMessage m WHERE m.createdAt < :limite")
                .setParameter("limite", limite)
                .executeUpdate();
    }
}
