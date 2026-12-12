# Déploiement cluster MysteryCity (multi-nœuds WildFly)

## Architecture

| Couche | Mécanisme | Config requise |
|---|---|---|
| Sessions HTTP | Infinispan (`<distributable/>`, DTO `SessionUser`) | `standalone-ha.xml` (JGroups + caches déjà présents) |
| Auth WebSocket | `HandshakeRequest.getHttpSession()` → attribut `userId` répliqué | idem |
| **Events WS inter-nœuds** | **Topic JMS `wsEvents` (ActiveMQ Artemis clusterisé via JGroups)** — `WsEventBus` publie, `WsEventListener` livre aux sessions locales de chaque nœud | subsystem `messaging-activemq` + canal JGroups `activemq-cluster` (voir ci-dessous) |
| Salles `/ws/rooms/{code}` | État 100 % en mémoire du nœud → **affinité par code au LB** | `haproxy.cfg` ou `nginx.conf` (backend `mc_ws_rooms`, hash cohérent sur l'URI) |
| `/ws/notifications/{userId}` | Bus JMS → push temps réel sur **tous** les nœuds + hash par userId au LB | `mc_ws_notif` |
| `/ws/leaderboard` | Bus JMS → broadcast sur tous les nœuds | round-robin OK |

## Modifications serveur (standalone-ha.xml)

### 1. Extension

```xml
<extension module="org.wildfly.extension.messaging-activemq"/>
```

### 2. Canal JGroups (dans `<subsystem xmlns="urn:jboss:domain:jgroups:10.0">`)

```xml
<channel name="activemq-cluster" stack="udp" cluster="activemq-cluster"/>
```

### 3. Subsystem messaging-activemq (avant `<subsystem metrics>`)

```xml
<subsystem xmlns="urn:jboss:domain:messaging-activemq:18.0">
    <server name="default" persistence-enabled="true">
        <security enabled="false"/>   <!-- TODO prod : elytron-domain + credentials -->
        <cluster password="${jboss.messaging.cluster.password:CHANGE ME!!}"/>
        <journal type="ASYNCIO" file-size="102400" min-files="2"/>
        <shared-store-primary/>
        <security-setting name="#">
            <role name="guest" send="true" consume="true"
                  create-non-durable-queue="true" delete-non-durable-queue="true"/>
        </security-setting>
        <address-setting name="#" dead-letter-address="jms.queue.DLQ"
                         expiry-address="jms.queue.ExpiryQueue"
                         max-size-bytes="10485760" page-size-bytes="2097152"
                         message-counter-history-day-limit="10"/>
        <http-connector name="http-connector" socket-binding="http" endpoint="http-acceptor"/>
        <in-vm-connector name="in-vm" server-id="0"/>
        <http-acceptor name="http-acceptor" http-listener="default"/>
        <in-vm-acceptor name="in-vm" server-id="0"/>
        <jgroups-broadcast-group name="bg-group1" jgroups-cluster="activemq-cluster" connectors="http-connector"/>
        <jgroups-discovery-group name="dg-group1" jgroups-cluster="activemq-cluster"/>
        <cluster-connection name="my-cluster" address="jms"
                            connector-name="http-connector" discovery-group="dg-group1"/>
        <jms-queue name="ExpiryQueue" entries="java:/jms/queue/ExpiryQueue"/>
        <jms-queue name="DLQ" entries="java:/jms/queue/DLQ"/>
        <jms-topic name="wsEvents" entries="java:/topic/wsEvents"/>
        <connection-factory name="InVmConnectionFactory" entries="java:/ConnectionFactory" connectors="in-vm"/>
        <connection-factory name="RemoteConnectionFactory" entries="java:jboss/exported/jms/RemoteConnectionFactory" connectors="http-connector"/>
        <pooled-connection-factory name="activemq-ra" entries="java:/JmsXA java:jboss/DefaultJMSConnectionFactory" connectors="in-vm" transaction="xa"/>
    </server>
</subsystem>
```

> **Important** : `<shared-store-primary/>` suppose un shared store (par ex.
> NFS) pour la persistance du journal. Pour un cluster sans stockage partagé,
> remplacer par `<shared-store-secondary/>` sur les nœuds secondaires ou
> évaluer `persistence-enabled="false"` (acceptable : les événements WS sont
> éphémères, une perte à la coupure = simple décalage de notification).

### 4. Sécurité prod

- `<security enabled="false"/>` est un raccourci de dev : le broker écoute
  sur le listener HTTP (port 8080) → **tout client peut publier sur le topic**.
  En prod : `<security elytron-domain="ApplicationDomain"/>` + rôle guest
  restreint, ou isoler le `http-connector` sur un socket-binding interne.
- Changez `jboss.messaging.cluster.password` (mot de passe du cluster broker).

## Côté application — rien à faire

`WsEventBus`/`WsEventListener` gèrent tout : publication JMS + livraison
aux sessions locales + anti double livraison (champ `noeud`). Si le broker
est indisponible, le système dégrade en livraison locale (mono-nœud).

## Vérification

```bash
# Le broker doit être actif dans server.log :
grep "Server is now active" standalone/log/server.log

# Pas de warning WsEventBus/WsEventListener après un test WS :
grep -i "WsEvent" standalone/log/server.log | tail
```
