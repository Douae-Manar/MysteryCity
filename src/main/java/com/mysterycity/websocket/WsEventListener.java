package com.mysterycity.websocket;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import jakarta.annotation.Resource;
import jakarta.ejb.ConcurrencyManagement;
import jakarta.ejb.ConcurrencyManagementType;
import jakarta.ejb.Singleton;
import jakarta.ejb.Startup;
import jakarta.jms.Connection;
import jakarta.jms.ConnectionFactory;
import jakarta.jms.JMSException;
import jakarta.jms.Message;
import jakarta.jms.MessageConsumer;
import jakarta.jms.Session;
import jakarta.jms.TextMessage;
import jakarta.jms.Topic;
import jakarta.json.Json;
import jakarta.json.JsonObject;
import java.io.StringReader;
import java.util.logging.Level;
import java.util.logging.Logger;

@Startup
@Singleton
@ConcurrencyManagement(ConcurrencyManagementType.BEAN)
public class WsEventListener {

    private static final Logger LOG = Logger.getLogger(WsEventListener.class.getName());

    @Resource(lookup = "java:/ConnectionFactory")
    private ConnectionFactory connectionFactory;

    @Resource(lookup = "java:/topic/wsEvents")
    private Topic wsEvents;

    private Connection connection;
    private Session session;
    private MessageConsumer consumer;

    // Démarre l'écoute
    @PostConstruct
    public void demarrer() {
        try {
            connection = connectionFactory.createConnection();
            session = connection.createSession(false, Session.AUTO_ACKNOWLEDGE);
            consumer = session.createConsumer(wsEvents);
            consumer.setMessageListener(this::surMessage);
            connection.start();
        } catch (JMSException | RuntimeException e) {
            LOG.log(Level.WARNING, "WsEventListener : consumer JMS impossible", e);
        }
    }

    // Arrête l'écoute
    @PreDestroy
    public void arreter() {
        try {
            if (consumer != null) consumer.close();
            if (session != null) session.close();
            if (connection != null) connection.close();
        } catch (JMSException | RuntimeException e) {
            LOG.log(Level.FINE, "WsEventListener : fermeture", e);
        }
    }

    // Reçoit événement JMS
    private void surMessage(Message message) {
        try {
            if (!(message instanceof TextMessage tm)) return;
            String corps = tm.getText();
            JsonObject env = Json.createReader(new StringReader(corps)).readObject();

            // Anti double livraison
            if (WsEventBus.noeudId().equals(env.getString("noeud", ""))) return;

            WsEventBus.livrerLocal(
                    env.getString("canal", ""),
                    env.getString("cle", ""),
                    env.getString("charge", ""));
        } catch (JMSException | RuntimeException e) {
            // Un message malformé ne doit pas tuer le listener.
            LOG.log(Level.WARNING, "WsEventListener : message ignoré", e);
        }
    }
}

