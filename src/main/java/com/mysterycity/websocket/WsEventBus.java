package com.mysterycity.websocket;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.Resource;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.spi.CDI;
import jakarta.jms.Connection;
import jakarta.jms.ConnectionFactory;
import jakarta.jms.JMSException;
import jakarta.jms.Session;
import jakarta.jms.Topic;
import jakarta.json.Json;
import java.net.InetAddress;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

@ApplicationScoped
public class WsEventBus {

    private static final Logger LOG = Logger.getLogger(WsEventBus.class.getName());
    private static final String NOEUD_ID = resoudreNoeudId();

    @Resource(lookup = "java:/ConnectionFactory")
    private ConnectionFactory connectionFactory;

    @Resource(lookup = "java:/topic/wsEvents")
    private Topic wsEvents;

    private Connection connection;
    private Session session;

    private static WsEventBus instance;

    @PostConstruct
    void enregistrer() {
        instance = this;
    }

    // Accès au bus
    public static WsEventBus get() {
        WsEventBus b = instance;
        if (b == null) {
            try {
                b = CDI.current().select(WsEventBus.class).get();
            } catch (Exception e) {
                return null;
            }
        }
        return b;
    }

    // ID du nœud
    public static String noeudId() {
        return NOEUD_ID;
    }

    // Publie sur le bus
    public void publier(String canal, String cle, String chargeJson) {
        livrerLocal(canal, cle, chargeJson);
        try {
            String enveloppe = Json.createObjectBuilder()
                    .add("noeud", NOEUD_ID)
                    .add("canal", canal)
                    .add("cle", cle == null ? "" : cle)
                    .add("charge", chargeJson)
                    .build()
                    .toString();
            Session s = contexte();
            synchronized (s) {
                s.createProducer(wsEvents).send(s.createTextMessage(enveloppe));
            }
        } catch (Exception e) {
            LOG.log(Level.WARNING, "WsEventBus : relais JMS indisponible", e);
        }
    }

    // Contexte JMS
    private synchronized Session contexte() throws JMSException {
        if (session == null) {
            connection = connectionFactory.createConnection();
            connection.start();
            session = connection.createSession(false, Session.AUTO_ACKNOWLEDGE);
        }
        return session;
    }

    // Livre en local
    public static void livrerLocal(String canal, String cle, String chargeJson) {
        try {
            switch (canal) {
                case "room" -> SalleWebSocket.diffuserLocal(cle, chargeJson);
                case "user" -> SalleWebSocket.envoyerPriveLocal(Long.valueOf(cle), chargeJson);
                case "notification" -> NotificationWebSocket.diffuserLocal(Long.valueOf(cle), chargeJson);
                case "leaderboard" -> LeaderboardWebSocket.diffuserLocal(chargeJson);
                default -> {  }
            }
        } catch (Exception e) {
            LOG.log(Level.WARNING, "WsEventBus : livraison locale impossible", e);
        }
    }

    // Résout ID nœud
    private static String resoudreNoeudId() {
        try {
            return InetAddress.getLocalHost().getHostName();
        } catch (Exception e) {
            return "noeud-" + UUID.randomUUID();
        }
    }
}

