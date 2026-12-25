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

/**
 * ============================================================================
 * WsEventBus — Bus d'événements WebSocket inter-nœuds via JMS/ActiveMQ.
 * ============================================================================
 * Problème cluster : les endpoints WS (/ws/notifications, /ws/leaderboard,
 * messages privés, et les broadcasts de salle déclenchés par du REST qui
 * peut tomber sur un autre nœud) ont leurs sessions connectées sur UN SEUL
 * nœud. Sans relais, un événement produit sur le nœud A n'atteint jamais
 * les clients connectés au nœud B.
 *
 * Solution : topic JMS "wsEvents" (ActiveMQ Artemis clusterisé via JGroups
 * dans standalone-ha.xml). Chaque nœud publie l'événement ; TOUS les nœuds
 * (dont l'émetteur) le reçoivent via WsEventListener et livrent aux
 * sessions LOCALES seulement. Le champ "noeud" permet à l'émetteur de ne
 * pas se redistribuer son propre message (il l'a déjà livré en local).
 *
 * Canaux :
 *   "room"         cle = code de salle      → SalleWebSocket.diffuserLocal
 *   "user"         cle = userId             → SalleWebSocket.envoyerPriveLocal
 *   "notification" cle = userId             → NotificationWebSocket.diffuserLocal
 *   "leaderboard"  cle = (vide)             → LeaderboardWebSocket.diffuserLocal
 *
 * DÉGRADATION : si le broker JMS est indisponible, publier() a déjà livré
 * localement — le comportement retombe sur l'instance unique (mono-nœud).
 * ============================================================================
 */
@ApplicationScoped
public class WsEventBus {

    private static final Logger LOG = Logger.getLogger(WsEventBus.class.getName());
    private static final String NOEUD_ID = resoudreNoeudId();

    // ConnectionFactory NATIVE du broker (java:/ConnectionFactory, in-vm) —
    // PAS la pooled-connection-factory JCA : celle-ci est RequestScoped et
    // refuse createConnection() hors contexte de requête (threads WS).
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

    /**
     * Instance du bus. Le bean est lazy : on force l'instanciation via CDI
     * au premier appel (le @PostConstruct mémorise ensuite l'instance).
     * Renvoie null uniquement si CDI est indisponible (tests unitaires).
     */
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

    /** Identifiant du nœud — émetteur des événements (anti double livraison). */
    public static String noeudId() {
        return NOEUD_ID;
    }

    /**
     * Publie un événement aux sessions locales PUIS au topic cluster.
     * L'émetteur livre immédiatement en local (latence nulle pour ses
     * propres clients) ; les autres nœuds reçoivent via WsEventListener.
     *
     * @param canal       "room" | "user" | "notification" | "leaderboard"
     * @param cle         code de salle ou userId selon le canal ("" sinon)
     * @param chargeJson  payload JSON déjà sérialisé
     */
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
            // Broker indisponible : la livraison locale a déjà eu lieu,
            // on dégrade proprement vers le comportement mono-nœud.
            LOG.log(Level.WARNING, "WsEventBus : relais JMS indisponible", e);
        }
    }

    /**
     * Session JMS partagée, créée une fois depuis la ConnectionFactory
     * native. Thread-safe via synchronized à l'usage.
     */
    private synchronized Session contexte() throws JMSException {
        if (session == null) {
            connection = connectionFactory.createConnection();
            connection.start();
            session = connection.createSession(false, Session.AUTO_ACKNOWLEDGE);
        }
        return session;
    }

    /**
     * Livre un événement aux sessions LOCALES de ce nœud uniquement.
     * Appelé par publier() (livraison émetteur) et par WsEventListener
     * (livraison inter-nœuds, après filtrage du champ "noeud").
     */
    public static void livrerLocal(String canal, String cle, String chargeJson) {
        try {
            switch (canal) {
                case "room" -> SalleWebSocket.diffuserLocal(cle, chargeJson);
                case "user" -> SalleWebSocket.envoyerPriveLocal(Long.valueOf(cle), chargeJson);
                case "notification" -> NotificationWebSocket.diffuserLocal(Long.valueOf(cle), chargeJson);
                case "leaderboard" -> LeaderboardWebSocket.diffuserLocal(chargeJson);
                default -> { /* canal inconnu : ignoré */ }
            }
        } catch (Exception e) {
            LOG.log(Level.WARNING, "WsEventBus : livraison locale impossible", e);
        }
    }

    private static String resoudreNoeudId() {
        try {
            return InetAddress.getLocalHost().getHostName();
        } catch (Exception e) {
            return "noeud-" + UUID.randomUUID();
        }
    }
}
