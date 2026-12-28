# Mystery City — Backend

Backend de la plateforme **Mystery City** (mini-jeux multijoueur et solo)
développé avec **Jakarta EE 10** — WildFly 41 + MySQL + Maven + Java 21.

> **Backend + frontend** : API REST (`/api/*`) + WebSocket (`/ws/*`) +
> frontend React/Vite dans `frontend/` (copie de build du projet frontend).

---

## Fonctionnalités

| Domaine | Détail |
|---|---|
| **Le Traître** | Multijoueur 6-10 (humains + bots IA) : rôles Citoyen/Détective/Traître, débat, vote, spectateurs |
| **Escape Room** | Coopératif 3-5 : 7 énigmes, 3 essais d'équipe, indices équitables, minuteur serveur 10 min |
| **Jeux solo** | Quiz QCM (4 catégories), énigmes, Memory, Arène chronométrée |
| **Multijoueur** | Créer/rejoindre une salle par code, lobby, bots IA, chat temps réel |
| **Progression** | XP, niveaux, déblocage de lieux, historique des tentatives |
| **Administration** | Modération questions/énigmes, règles de jeu, stats, maintenance IA |
| **IA** | Génération de questions/énigmes (multi-providers, fallback BDD), chat des bots, alertes admins |

---

## API REST — `/api`

| Groupe | Endpoints principaux |
|---|---|
| `/api/auth` | `register`, `login`, `logout`, `me`, `forgot-password`, `reset-password`, `oauth/google` |
| `/api/solo` | `challenges`, `quiz/categories`, `quiz-attempts`, `quiz-attempts/{id}/answers`, `challenges/{id}/questions`, `enigme-answers`, `memory-boards`, `memory-results`, `arena-results`, `hiddenobjects-*` |
| `/api/rooms` | `POST /` (créer, `vsAI` pour bots), `GET /mine`, `/{code}`, `/{code}/state`, `/{code}/players` (+`me`, `/{playerId}`), `/{code}/settings`, `/{code}/invitations`, `/{code}/matches`, `/{code}/votes`, `/{code}/investigations`, `/{code}/rematches`, `/{code}/puzzle-solutions`, `/{code}/clue-reveals` |
| `/api/attempts` | Historique des tentatives |
| `/api/notifications` | `GET /mine`, marquage lu |
| `/api/feedback` | Avis joueurs |
| `/api/leaderboard` | `GET /`, `/rank`, `/around` |
| `/api/admin/*` | users (xp/level/role/delete), questions, enigmes, regles, feedbacks, stats, maintenance — **ADMIN requis** |
| `/api/health` | `{status, database, ia}` — 503 si BDD down |

**Authentification** : cookie `JSESSIONID` (httpOnly) — envoyer
`credentials: 'include'` côté frontend. Sessions HTTP répliquées entre
nœuds (`<distributable/>` + DTO `SessionUser` Serializable).

## WebSocket — `/ws`

| Endpoint | Usage |
|---|---|
| `/ws/rooms/{code}` | Lobby + jeu temps réel : `ready`, `chat`, `investigate`, `vote`, `puzzle_answer`, `reveal_clue`, `leave_game` |
| `/ws/notifications/{userId}` | Notifications push (XP, invitations) |
| `/ws/leaderboard` | Classement live |

Handshake authentifié par le cookie de session. **Cluster** : l'état des
salles est par nœud → affinité par code au load balancer
(`deploy/haproxy.cfg`, `deploy/nginx.conf`) ; les événements
notifications/leaderboard/messages sont distribués entre nœuds via un bus
JMS (topic `java:/topic/wsEvents`).

---

## Authentification

- **Comptes locaux** : register/login + reset mot de passe (jeton hashé,
  usage unique, 30 min)
- **Google OAuth** : `GET /api/auth/oauth/google` → callback → session
- **Facebook** : tâche éliminée — pas d'endpoint Facebook dans cette version

---

## Structure

```
MysteryCity/
├── pom.xml                        # WAR, Jakarta EE 10, Java 21
├── database/                      # schema.sql + data.sql
├── deploy/                        # haproxy.cfg, nginx.conf (cluster)
└── src/main/
    ├── java/com/mysterycity/
    │   ├── rest/                  # 16 resources JAX-RS
    │   ├── service/               # métier CDI (@ApplicationScoped)
    │   ├── dao/                   # JPA (GenericDAO)
    │   ├── entity/                # 17 entités JPA
    │   ├── websocket/             # 3 endpoints WS + bus JMS
    │   ├── security/              # AuthFilter (/api), AdminSecurityFilter, WsAuth, LoginThrottle
    │   ├── bean/                  # UtilisateurSession, SessionUser (DTO session)
    │   ├── dto/                   # transport
    │   └── config/                # EnvConfig (variables d'env)
    ├── resources/META-INF/persistence.xml
    └── webapp/WEB-INF/            # web.xml, beans.xml, jboss-web.xml
```

---

## Installation

**Prérequis** : JDK 21, WildFly 41, MySQL 8, Maven.

```bash
# 1. Base de données
mysql -u root -p < database/schema.sql
mysql -u root -p < database/data.sql

# 2. Datasource WildFly : java:/MysqlDS → jdbc:mysql://localhost:3306/mysterycity
#    (driver com.mysql installé comme module WildFly)

# 3. Build + déploiement
./mvnw clean package          # → target/mysterycity.war
# copier le war dans standalone/deployments/ de WildFly
```

**URL** : `http://localhost:8080/mysterycity/api/health`

### Configuration (variables d'environnement)

| Variable | Rôle |
|---|---|
| `APP_ENV` | `dev`/`test`/`local` → expose `devResetUrl` ; sinon masqué (défaut prod) |
| `APP_FRONTEND_URL` | URL du frontend (redirections OAuth) |
| `CORS_ALLOWED_ORIGINS` | Whitelist CORS |
| `IA_API_KEY[_N]` | Clés providers IA — **clé API Gemini** (`AIza...` depuis aistudio.google.com). Un jeton OAuth (`AQ.`/`ya29.`) est refusé (401 `ACCESS_TOKEN_TYPE_UNSUPPORTED`) → `ia: indisponible` et repli BDD |
| `GOOGLE_CLIENT_ID` / `GOOGLE_CLIENT_SECRET` | OAuth Google |

---

## Génération IA des questions (quiz / énigmes / Memory)

Pipeline complet, questions **jamais stockées en BDD** sauf si répondues :

1. **Génération** — `POST /api/solo/quiz-attempts?category=X&topic=Y` →
   `GenerateurQuestionsIA.generer()` envoie le prompt à Gemini
   (JSON strict : question + 4 options + index de la bonne réponse).
   `topic` remplace le thème générique de la catégorie.
2. **Vérification** — `verifierQCM()` : un 2ᵉ appel IA indépendant
   re-détermine la bonne option de chaque question ; désaccord ou JSON
   malformé → question rejetée.
3. **Mémoire** — questions valides en cache (`CacheQuestionsIA`, ids
   synthétiques négatifs), envoyées au joueur **sans** la bonne réponse.
4. **Notation** — `POST /api/solo/quiz-attempts/{id}/answers` note instantanément depuis
   le cache (pas de rappel IA), puis `completeAttempt` (XP une seule fois,
   déblocage du défi suivant).
5. **Persistance minimale** — seules les questions répondues sont
   persistées (`questionDAO.create` + `attempt_answers`) pour
   l'historique et l'anti-répétition.

**Fallback** : IA indisponible (clé absente/invalide, quota, timeout) →
réserve BDD du défi QUIZ (`questions.challenge_id = 1`, QCM uniquement).
Multi-providers : `ia.api.url/key/model` puis `.2`, `.3`, `.4` — chaque
provider a son circuit breaker (3 échecs → pause 60 s).
`GET /api/health` → `ia: disponible|indisponible`.

---

## Tests

```bash
./mvnw test        # tests unitaires (31)
```

Vérifié : API REST, WebSocket (8 scénarios : room, chat, leaderboard,
auth), health check, cluster (sessions répliquées + bus JMS).
