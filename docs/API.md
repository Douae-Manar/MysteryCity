# API Mystery City — Documentation

Backend Jakarta EE 10. Base REST : `/api` — WebSocket : `/ws/*`.
Authentification par cookie `JSESSIONID` ; le frontend React doit envoyer
`credentials: 'include'` (CORS autorisé par `CorsFilter`).

## Authentification `/api/auth`

| Méthode | Chemin | Description |
|---|---|---|
| POST | `/register` | Inscription → 201 ou 409 |
| POST | `/login` | Connexion → 200 + cookie session (id de session changé) |
| POST | `/logout` | Déconnexion → 204 |

`GET /api/me` → profil du joueur connecté (401 sinon).

**OAuth Google** : `GET /api/auth/oauth/google` → 302 vers Google →
`GET /api/auth/oauth/google/callback` → session créée + 302 vers le frontend.
Nécessite `src/main/resources/oauth.properties` (client_id/secret/redirect.uri).

**Routes publiques** : `/health`, `/auth/*`, OPTIONS.
**Routes protégées** : toutes les autres `/api/*` (401 sans session).
**Admin** : `/api/admin/*` exige le rôle `ADMIN` (403 sinon).

## Ville `/api/city`

| Méthode | Chemin | Description |
|---|---|---|
| GET | `/` | État de la ville (niveaux, lieux, verrouillé/disponible/terminé) |

## Salles `/api/rooms` (Le Traître, Escape Room)

| Méthode | Chemin | Description |
|---|---|---|
| POST | `/` | Crée une room {game, maxPlayers, debateSeconds, fillWithBots} → 201+Location |
| POST | `/ai` | Room complétée par des IA {game, totalPlayers, debateSeconds} |
| GET | `/{code}` | État de la salle |
| GET | `/{code}/etat` | État + vérification minuteurs (polling de secours) |
| POST | `/{code}/join` | Rejoindre par code |
| POST | `/{code}/leave` | Quitter |
| POST | `/{code}/kick` | Hôte retire un joueur {userId} |
| PUT | `/{code}/settings` | Hôte : {maxPlayers, debateSeconds, fillWithBots} (LOBBY) |
| POST | `/{code}/invite` | Hôte : invitation {userId} |
| POST | `/{code}/ready` | {ready: bool} |
| POST | `/{code}/start` | Hôte : lance la partie (Traître ou Escape Room) |
| POST | `/{code}/vote` | {targetPlayerId?} — le votant est résolu depuis la session |
| POST | `/{code}/investigate` | {targetPlayerId} — détective résolu depuis la session |
| POST | `/{code}/replay` | Retour au lobby |
| POST | `/{code}/resolve` | Escape Room : {puzzleId, solution} |
| POST | `/{code}/clue` | Escape Room : {puzzleId} — indice personnel. Réponse : `{idIndice, texte, ia}` — `ia:true` + `idIndice:null` si l'indice est généré par IA (quota d'indices fixes épuisé) |

Erreurs `join` : `not_found`, `expired`, `started`, `full`, `kicked`, `already_playing`.

## Tentatives `/api/attempts` (jeux solo)

| Méthode | Chemin | Description |
|---|---|---|
| POST | `/` | Démarre une tentative ?challengeId= → 201 |
| GET | `/me` | Mes tentatives |
| GET | `/{id}` | Détail (propriétaire uniquement) |
| POST | `/{id}/answers` | {questionId, userAnswer} |
| POST | `/{id}/complete` | Termine + XP (une seule fois) |

## Solo `/api/solo`

| Méthode | Chemin | Description |
|---|---|---|
| GET | `/challenges?location=&level=` | Défis d'un lieu |
| GET | `/challenges/{id}/questions` | Questions du défi SANS `correctAnswer` |
| POST | `/quiz/start?category=` | Quiz : attemptId + 5 questions aléatoires non vues (IA si configurée) |
| POST | `/quiz/submit` | {attemptId, answers:[{questionId, answer}]} |
| GET | `/memory/plateau` | Plateau Memory IA : `{theme, paires:[{a,b}]}` — 404 si IA non configurée (fallback cartes frontend) |
| POST | `/memory/submit` | {attempts, timeSeconds} |
| POST | `/enigme/submit` | {attemptId, questionId, answer} → {correct} |
| POST | `/arena/start?category=` | Quiz chronométré de l'Arène (`timePerQuestion` adaptatif selon historique) |

Notes IA : les questions générées par IA ont des `id` **négatifs** — les
renvoyer tels quels dans les soumissions, ne jamais les interpréter.
Les messages `secret_mission` arrivent en WebSocket privé (voir WS).

## Classement `/api/leaderboard`

| Méthode | Chemin | Description |
|---|---|---|
| GET | `/` | Top joueurs par XP (?limit=10) |
| GET | `/rank` | Rang de l'utilisateur connecté |
| GET | `/around?count=` | Joueurs autour de l'utilisateur |

## Notifications `/api/notifications`

| Méthode | Chemin | Description |
|---|---|---|
| GET | `/` | Notifications de l'utilisateur |
| GET | `/unread` | Notifications non lues |
| GET | `/unread/count` | Nombre de non lues |
| PUT | `/{id}/read` | Marquer comme lue |
| PUT | `/read-all` | Tout marquer comme lu |
| DELETE | `/{id}` | Supprimer une notification |

## Feedback `/api/feedback`

| Méthode | Chemin | Description |
|---|---|---|
| POST | `/` | Avis (note 1-5, 500 caractères, 1 par partie) |

## Paramètres et compte `/api/settings` `/api/account`

| Méthode | Chemin | Description |
|---|---|---|
| GET | `/settings` | Paramètres (lightMode) |
| PUT | `/settings` | Modifier paramètres |
| DELETE | `/account` | Supprimer le compte (anonymisation) |

## Admin `/api/admin` (rôle ADMIN requis)

| Méthode | Chemin | Description |
|---|---|---|
| GET | `/users` | Liste des utilisateurs |
| PUT | `/users/{id}/xp` | Modifier XP d'un utilisateur |
| GET | `/regles` | Règles du jeu (XP, seuils, durées) |
| PUT | `/regles` | Modifier les règles |
| GET | `/enigmes` | Liste des énigmes Escape Room |
| POST | `/enigmes` | Créer une énigme |
| PUT | `/enigmes/{id}` | Modifier une énigme |
| DELETE | `/enigmes/{id}` | Supprimer une énigme |
| GET | `/questions` | Liste des questions |
| POST | `/questions` | Créer une question |
| PUT | `/questions/{id}` | Modifier une question |
| DELETE | `/questions/{id}` | Supprimer une question |
| GET | `/feedbacks` | Liste des feedbacks |
| GET | `/stats` | Statistiques (joueurs, parties par jour, taux de réussite) |

## WebSocket `/ws/*`

| Chemin | Description |
|---|---|
| `/ws/rooms/{code}` | Communication temps réel dans une room (chat, phase, vote, etc.) |
| `/ws/notifications/{userId}` | Notifications temps réel (auth par cookie de session) |
| `/ws/leaderboard` | Classement poussé à chaque gain d'XP |

Messages privés notables (envoyés uniquement au joueur concerné) :
`role_assigned` (rôle Traître), `clue_revealed` (indice Escape, `ia:true`
si généré par IA), `secret_mission` (mission secrète IA au début du
Traître — `{type, text}`, une seule fois, optionnel).

**Tests WS** : `scripts/test-ws.ps1` (auth cookie, room_state, rejet sans
cookie, leaderboard) — Postman ne couvre pas les WebSockets.

## Health

| Méthode | Chemin | Description |
|---|---|---|
| GET | `/health` | Statut du serveur → `{"status":"UP"}` |

## Tests Postman

Collection importable : `docs/postman/mystery-city.postman_collection.json`
(Import → Collections → Import). Exécuter dans l'ordre : `Auth/register` ou
`Auth/login` d'abord (le cookie de session est conservé automatiquement),
puis les dossiers dans l'ordre. Les scripts de test capturent
`userId`, `code`, `challengeId`, `questionId`, `attemptId` automatiquement.
