# Mystery City Backend - Jakarta EE

Backend Jakarta EE pour le jeu web **Mystery City** — Akouhan Imane (ENSIAS).

## Technologies

- Jakarta EE 10 (JAX-RS, CDI, JPA, WebSocket)
- WildFly 41
- MySQL 8
- Maven

## Ce qui a été implémenté (backend)

### Authentification
- Inscription avec mot de passe haché (BCrypt)
- Connexion/déconnexion avec session HTTP (`JSESSIONID`)
- Protection contre la fixation de session (`changeSessionId()`)
- OAuth Google (JAX-RS, redirection Google)

### Progression et jeux solo
- Quiz (Bibliothèque) — 5 questions, score sur 100
- Memory (Forêt) — 6 paires, score selon efficacité + rapidité
- Énigmes logiques (Laboratoire) — 5 énigmes, normalisation des réponses
- Arène chronométrée — 20s par question
- XP et niveaux — calcul automatique, déblocage des jeux
- Ville (`GET /api/city`) — état des lieux (verrouillé/disponible/terminé)

### Rooms multijoueur (Le Traître)
- Création de rooms (code 6 caractères), IA optionnelle
- Lobby (prêt, kick, hôte, invitation)
- Moteur de phases (Instructions → Rôle → Enquête → Débat → Vote → Résultat)
- Minuteurs côté serveur (`ManagedScheduledExecutorService`)
- Chat (200 caractères, 1 message/2s)
- Vote et victoire (égalité gérée, exclusion)
- Joueurs IA (pseudos fixes, vote aléatoire selon rôle)
- Déconnexions (remplacement par IA après 30s)
- XP après victoire (120/30/10)

### Escape Room
- Réutilisation des rooms (3 à 5 joueurs)
- Énigmes coopératives avec indices répartis
- Minuteur 10 minutes
- IA qui partagent leurs indices

### Transversal
- Classement (`GET /api/leaderboard`)
- Notifications (invitation, XP, niveau)
- Feedbacks (note 1-5, 500 caractères)
- Paramètres et compte (`GET/PUT /api/settings`, `DELETE /api/account`)
- API admin (CRUD questions/énigmes, modification XP/seuils, statistiques)
- Tâches planifiées (`@Schedule` — nettoyage des rooms expirées)
- WebSocket (`/ws/rooms/{code}`, `/ws/leaderboard`)

### Documentation et tests
- API complète documentée dans `docs/API.md`
- 31 tests JUnit 5 + Mockito (score, XP, rôles, votes)

## Structure du code

```
src/main/java/com/mysterycity/
├── entity/          # Entités JPA (User, GameSession, Enigme, ...)
├── dao/             # DAOs JPA (@PersistenceContext, GenericDAO)
├── service/         # Logique métier CDI @ApplicationScoped
├── rest/            # Resources JAX-RS @RequestScoped
├── websocket/       # SalleWebSocket, LeaderboardWebSocket
├── security/        # AuthFilter, AdminSecurityFilter
├── bean/            # UtilisateurSession (session HTTP)
└── dto/             # DTOs de requêtes
```

## Installation (BK-23)

### Prérequis

| Outil | Version |
|---|---|
| JDK | 21 |
| Maven | 3.9+ (ou utiliser `mvnw.cmd` inclus) |
| WildFly | 41.0.1.Final |
| MySQL | 8.x |

### 1. Base de données MySQL

Créer la base et l'utilisateur :

```sql
CREATE DATABASE mysterycity CHARACTER SET utf8mb4;
CREATE USER 'mystery'@'localhost' IDENTIFIED BY 'votre_mot_de_passe';
GRANT ALL PRIVILEGES ON mysterycity.* TO 'mystery'@'localhost';
```

### 2. Datasource JNDI dans WildFly

Éditer `wildfly-41.0.1.Final/standalone/configuration/standalone.xml`
et ajouter dans `<datasources>` :

```xml
<datasource jndi-name="java:/MysteryCityDS" pool-name="MysteryCityDS">
    <connection-url>jdbc:mysql://127.0.0.1:3306/mysterycity?useSSL=false&amp;serverTimezone=UTC&amp;allowPublicKeyRetrieval=true</connection-url>
    <driver>mysql</driver>
    <security>
        <user-name>mystery</user-name>
        <password>votre_mot_de_passe</password>
    </security>
</datasource>
```

Le schéma est créé automatiquement au premier démarrage
(`hibernate.hbm2ddl.auto=update` dans `persistence.xml`).

### 3. Configuration OAuth Google

Éditer `src/main/resources/oauth.properties` :

```properties
google.client.id=VOTRE_CLIENT_ID
google.client.secret=VOTRE_CLIENT_SECRET
google.redirect.uri=http://localhost:8080/mystery-city/api/auth/oauth/google/callback
google.scope=openid email profile
app.frontend.url=http://localhost:3000
```

Dans Google Cloud Console, l'URI de redirection autorisée doit être :
`http://localhost:8080/mystery-city/api/auth/oauth/google/callback`

### 4. Génération de questions par IA (optionnel)

Éditer `src/main/resources/ia.properties` :

```properties
ia.api.key=VOTRE_CLE   # https://aistudio.google.com → Get API key (gratuit)
ia.api.model=gemini-2.0-flash
```

Avec une clé, les quiz et l'Arène génèrent leurs questions QCM à la volée
(double vérification IA, jamais stockées en BDD — seules les questions
répondues sont historisées). Sans clé, le jeu utilise la réserve BDD.

### 5. Build

```bash
./mvnw.cmd clean package
# produit target/mystery-city-backend.war
```

### 6. Déploiement

Copier le WAR dans WildFly :

```
cp target/mystery-city-backend.war \
   wildfly-41.0.1.Final/standalone/deployments/
```

Démarrer WildFly :

```bash
# Windows
wildfly-41.0.1.Final/bin/standalone.bat

# Linux/Mac
wildfly-41.0.1.Final/bin/standalone.sh
```

### 7. Vérification

```
GET http://localhost:8080/mystery-city/api/health  →  {"status":"UP"}
```

Comptes de test (mot de passe `pass1234`) : `testeur1`, `testeur2`.

### 8. Tests

```bash
./mvnw.cmd test   # 31 tests unitaires
```

## Points importants pour le prof

- Architecture MVC : Resource → Service → DAO → JPA → MySQL
- CDI : `@Inject`, `@RequestScoped`, `@ApplicationScoped`, `@SessionScoped`
- JPA : `@PersistenceContext`, `EntityManager`, JPQL, `@Transactional`
- Session : `getSession()` avant `changeSessionId()`, cookie HttpOnly
- Sécurité : mot de passe haché, filtrage par rôle, pas de fuite de données
- Code commenté en français sur les fonctions importantes
