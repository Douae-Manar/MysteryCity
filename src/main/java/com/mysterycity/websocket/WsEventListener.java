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

/**
 * ============================================================================
 * WsEventListener — Réception des événements WS inter-nœuds (topic JMS).
 * ============================================================================
 * Chaque nœud WildFly du cluster reçoit TOUS les messages publiés sur le
 * topic "wsEvents" (ActiveMQ Artemis clusterisé via JGroups). Le message
 * émis par un nœud est ignoré par ce même nœud (champ "noeud" — il a déjà
 * été livré localement par WsEventBus.publier) ; les AUTRES nœuds le
 * livrent à leurs sessions WebSocket locales.
 *
 * Implémentation : API JMS classique (Connection/Session/MessageConsumer)
 * sur la ConnectionFactory NATIVE java:/ConnectionFactory. Ni
 * @MessageDriven (exigerait une resource-adapter par défaut) ni JMSContext
 * injecté (RequestScoped — inutilisable hors requête HTTP, or les
 * événements naissent aussi sur des threads WebSocket/schedulés).
 *
 * Sans cluster, le topic boucle localement : l'émetteur se reconnaît et
 * ignore — aucune double livraison.
 * ============================================================================
 */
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

    @PostConstruct
    public void demarrer() {
        try {
            connection = connectionFactory.createConnection();
            session = connection.createSession(false, Session.AUTO_ACKNOWLEDGE);
            consumer = session.createConsumer(wsEvents);
            consumer.setMessageListener(this::surMessage);
            connection.start();
        } catch (JMSException | RuntimeException e) {
            // Broker indisponible : le bus dégrade en livraison locale,
            // le listener n'est simplement pas actif.
            LOG.log(Level.WARNING, "WsEventListener : consumer JMS impossible", e);
        }
    }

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

    private void surMessage(Message message) {
        try {
            if (!(message instanceof TextMessage tm)) return;
            String corps = tm.getText();
            JsonObject env = Json.createReader(new StringReader(corps)).readObject();

            // Anti double livraison : l'émetteur a déjà livré en local.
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
