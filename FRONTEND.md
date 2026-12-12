# Mystery City — Guide Frontend (tâches de Manar, de A à Z)

**Backend :** `http://localhost:8080/mystery-city` (context path `/mystery-city`, API sous `/api`)
**Principe :** toute la logique de jeu est côté serveur. Le frontend affiche et relaie — il ne décide JAMAIS des règles (rôles, victoire, temps, solutions restent serveur).

---

## RÈGLES D'OR (à respecter pour éviter les bugs front/back)

1. **Authentification par cookie** `JSESSIONID` — pas de token Bearer. `fetch(..., { credentials: "include" })` partout. Le WebSocket envoie le cookie automatiquement au handshake (même site).
2. **WebSocket = source de vérité temps réel** : toujours se connecter à `/ws/rooms/{code}` APRÈS login. Le REST `/etat` est le polling de secours.
3. **Ne jamais deviner les règles** : afficher ce que le serveur envoie (phases, `attemptsLeft`, `resolues`/`requises`).
4. **Les données privées arrivent en messages privés** (`role_assigned`, `clue_revealed`, `investigation_result`, `secret_mission`, `xp_awarded`) — ne jamais les mélanger au state public.
5. **Le serveur renvoie des erreurs métier** : HTTP 400/401/403/404/409 + `{ "erreur": "code" }` ou message WS `{"type":"error","message":"…"}` — les afficher telles quelles.
6. **Le temps restant = `phaseEndsAt`** (ISO-8601) — calculer le countdown côté client depuis ce timestamp, jamais depuis une durée locale.

---

## A. AUTHENTIFICATION & COMPTE

| Tâche | Endpoint | Détail |
|---|---|---|
| Inscription | `POST /api/auth/register` | `{username, email, password}` → 201. Valider email/format côté client aussi |
| Login | `POST /api/auth/login` | `{username, password}` → 200 + cookie. Erreur 401 = identifiants |
| Logout | `POST /api/auth/logout` | → 204, invalide le cookie |
| Mon profil | `GET /api/me` | User courant (pseudo, niveau, XP, lightMode…) |
| Modifier profil | `PUT /api/me` | username, email, lightMode uniquement |
| Google OAuth | `GET /api/auth/oauth/google` | Redirige vers Google (302) — bouton "Continuer avec Google" |
| Supprimer compte | `DELETE /api/account` | `{password}` requis pour comptes locaux (400 absent, 403 incorrect) → 204 ; **comptes Google : pas de password** (envoie `{}`) |
| Changer mot de passe | `PUT /api/me/password` | `{ancienMotDePasse, nouveauMotDePasse}` → 204 ; 400 si ancien faux ou nouveau < 6 car. |
| Mot de passe oublié | `POST /api/auth/forgot-password` | `{email}` → 200 `{message}` toujours identique (anti-énumération). **Pas de service email** : réponse inclut `devResetUrl` hors production → afficher le lien. Comptes Google ignorés |
| Reset mot de passe | `POST /api/auth/reset-password` | `{token, password}` (≥6 car.) → 200 ; 400 `jeton_invalide_ou_expire` (usage unique, 30 min) |

**Après login** : connecter `/ws/notifications/{userId}` pour recevoir XP/niveau/invitations en push.

---

## B. VILLE & JEUX SOLO

| Tâche | Endpoint | Réponse clé |
|---|---|---|
| Ville (jeux débloqués) | `GET /api/city` | `{levels:{level1:{locations:[{name,location,gameType,unlocked,completed,status}]}, level2, level3}}` — chaque lieu a son propre `unlocked`/`status` (AVAILABLE/LOCKED/COMPLETED) |
| Défis solo | `GET /api/solo/challenges?location=X&level=N` | Challenges (quiz/énigmes/memory/arena) |
| Questions d'un défi | `GET /api/solo/challenges/{id}/questions` | Questions QCM (id synthétique négatif = générées IA) |
| Quiz : catégories | `GET /api/solo/quiz/categories` | Catégories dispo |
| Quiz : démarrer | `POST /api/solo/quiz/start?category=X` | `{attemptId}` |
| Quiz : soumettre | `POST /api/solo/quiz/submit` | `{attemptId, answers:[{questionId, answer}]}` |
| Memory : plateau | `GET /api/solo/memory/plateau` | Plateau de paires (IA si dispo) |
| Memory : résultat | `POST /api/solo/memory/submit` | Score |
| Énigme solo : réponse | `POST /api/solo/enigme/submit` | `{answer}` → correction |
| Arène : démarrer | `POST /api/solo/arena/start` | Session arène (questions chrono) |
| Historique | `GET /api/attempts/me`, `GET /api/attempts/{id}` | Attempts passés |

---

## C. ROOMS — COMMUN (les 2 jeux)

### Création / lobby

```
POST /api/rooms          {game:"TRAITOR"|"ESCAPE_ROOM", maxPlayers, debateSeconds?, fillWithBots}
POST /api/rooms/ai       {game, totalPlayers, debateSeconds?}   // mode 100% IA
POST /api/rooms/{code}/join        // rejoindre par code/lien
POST /api/rooms/{code}/leave
POST /api/rooms/{code}/kick        {playerId}   // hôte seulement
POST /api/rooms/{code}/ready       {ready:true|false}
PUT  /api/rooms/{code}/settings    {maxPlayers?, debateSeconds?, fillWithBots?}  // hôte
POST /api/rooms/{code}/start       // hôte — 409 {erreur:"players"|"not_ready"|"status"}
POST /api/rooms/{code}/invite      {pseudo|userId}  // invitation → notification + WS room_invitation
POST /api/rooms/{code}/replay      // rejouer après FINISHED
GET  /api/rooms/mine              // room active du joueur (lobby/partie) — 404 no_active_room sinon. À appeler au démarrage de l'app pour restaurer la salle après refresh.
GET  /api/rooms/{code}             // état lobby
GET  /api/rooms/{code}/etat        // polling de secours + déclenche la vérif timeout serveur
```

**Contraintes :** TRAITOR `maxPlayers` 6-10 ; ESCAPE_ROOM 3-5. Le serveur refuse hors plage (400).

### `GET /etat` — champs communs

```json
{ "code", "game":"TRAITOR"|"ESCAPE_ROOM", "status":"LOBBY|RUNNING|FINISHED|CANCELLED",
  "maxPlayers", "minPlayers", "debateSeconds", "fillWithBots", "currentRound",
  "winnerSide", "currentPhase", "phaseEndsAt": "ISO-8601|null",
  "players":[{ "playerId", "userId", "pseudo", "isBot", "isReady", "isHost", "status":"ALIVE|EXCLUDED|LEFT" }] }
```

⚠️ **Le rôle n'est JAMAIS dans `/etat`** — il arrive en privé (`role_assigned`).

### Messages WS lobby (`/ws/rooms/{code}`)

`player_joined`, `player_left`, `player_kicked`, `ready_changed`, `host_changed`, `settings_changed`, `room_closed`, `room_invitation`, `kicked`, `room_state` (snapshot complet), `chat`, `error`.

### Historique chat (`room_state.messages`)

`room_state` inclut `messages` : les **50 derniers messages chat** de la salle (humains + IA), format identique au message `chat` live : `{userId?, pseudo, text, isBot?, time}`. À la connexion/reconnexion, **afficher cette liste dans l'historique** puis écouter les `chat` live — sans ça le joueur perd la conversation après un refresh. Le champ est absent si aucun message.

---

## D. LE TRAÎTRE — ce que le frontend doit faire

### Flux de jeu

1. **Lobby** : liste joueurs, boutons Prêt (toggle), hôte voit "Lancer" quand `motifRefus` OK. `debateSeconds` ∈ {60,90,120}.
2. **Start** → WS `game_started` puis `phase_started INSTRUCTIONS` (20s) → `ROLE_REVEAL` (10s).
3. **`role_assigned` (PRIVÉ, une fois)** : `{role:"CITIZEN|DETECTIVE|TRAITOR", ally?}` — `ally` = userId du complice (traîtres uniquement). **C'est la SEULE source du rôle — ne jamais le déduire.**
4. **Boucle par round** : `INVESTIGATION` (15s) → `DEBATE` (60/90/120s) → `VOTE` (30s) → `RESULT` (10s) → round suivant ou `FINISHED`.

### Actions

| Action | Où | Corps |
|---|---|---|
| Enquête (détective) | WS `investigate` ou `POST /{code}/investigate` | `{sessionId, detectivePlayerId, targetPlayerId}` → `investigation_result` PRIVÉ `{isTraitor}` |
| Voter | WS `vote` ou `POST /{code}/vote` | `{sessionPlayerId, targetPlayerId}` (null = passer) → `vote_ack` |
| Changer vote | même appel, nouvelle cible | autorisé pendant VOTE |
| Chat | WS `chat` | `{text}` ≤200 car., 1 msg/2s — `chat` broadcast `{pseudo, text, isExcluded?}` |
| Quitter | WS `leave_game` ou `POST /{code}/leave` | — |

### Messages à afficher

| Type | Contenu | Action UI |
|---|---|---|
| `phase_started` | `{phase, round, endsAt, durationSeconds}` | barre de progression + nom de phase |
| `phase_ended` | `{phase:"FINISHED"}` | la phase de vote se termine → le `vote_result`/`game_ended` suit ; ne pas afficher comme erreur |
| `countdown` | temps restant | mettre à jour le chrono |
| `role_assigned` | `{role, ally?}` | écran rôle privé + badge permanent discret |
| `secret_mission` | `{text}` | popup mission secrète (une fois) |
| `investigation_result` | `{isTraitor}` | afficher TRAÎTRE/INNOCENT au détective seul |
| `vote_progress` | qui a voté (`aVoted`) | pastilles "a voté" — **PAS la cible** |
| `vote_ack` | accusé perso | confirmation |
| `vote_result` | `{targetId, votes, tie...}` | révéler les voix après RESULT |
| `player_eliminated` / `role_revealed` | `{playerId, role}` | cinématique exclusion + rôle révélé |
| `game_ended` | `{gameResult:"INNOCENTS_WIN"|"TRAITORS_WIN", winnerSide}` | écran de fin + récap rôles |
| `xp_awarded` | `{xp}` | toast " +X XP " privé |
| `chat` | `{pseudo, text}` | bulle chat (canal spectateur séparé pour exclus) |

### Règles d'affichage critiques

- **Rôle = info privée** : carte rôle uniquement pour soi ; le camp adverse ne doit rien deviner du JSON.
- **Cible de vote secrète** : pendant VOTE n'afficher que `aVoted`, jamais `targetId` avant `vote_result`.
- **Détective** : pendant INVESTIGATION, les autres voient écran d'attente (ne pas révéler qui enquête).
- **Exclus** : statut `EXCLUDED` → lecture seule, chat isolé (le serveur gère les canaux).
- **Débat** : `debateSeconds` peut être 60/90/120 — lire `durationSeconds` du message, pas de constante.

---

## E. ESCAPE ROOM — ce que le frontend doit faire

### Règles à connaître (affichage)

- **7 énigmes** séquentielles, **3 essais par énigme partagés par l'équipe**
- **≥ 4 résolues = victoire** (`ESCAPED`), sinon `FAILED` ou `TIME_OUT` (10 min)
- Chaque joueur a **ses indices privés** — les indices des autres sont invisibles (par design, ils doivent se les dire en chat)

### `puzzlesJson` (dans `/etat` et `room_state`)

```json
"puzzles":[{ "puzzleId", "title", "description", "status":"LOCKED|IN_PROGRESS|SOLVED|SKIPPED",
              "order", "timeLimit", "attempts", "maxAttempts",
              "clues":[{ "clueId", "revealed":bool, "clueText": "…"|null }] }]
```

⚠️ `clueText` est `null` tant que le joueur n'a pas révélé l'indice — envoyer `reveal_clue` pour le voir.
⚠️ La **solution n'est JAMAIS envoyée** — le joueur tape sa réponse, le serveur vérifie.

### Actions

| Action | Endpoint | Corps |
|---|---|---|
| Révéler son indice | WS `reveal_clue` ou `POST /{code}/clue` | `{puzzleId}` → `clue_revealed` PRIVÉ `{clueText, ia?}` ou REST `{idIndice, texte, ia}` |
| Soumettre réponse | WS `puzzle_answer` ou `POST /{code}/resolve` | `{puzzleId, solution}` (userId vient de la session, ne pas l'envoyer) → `{succes, attemptsLeft, puzzleSkipped?, message}` |
| Indices du joueur | via `/etat` → `puzzles[].clues[]` ou WS `clue_revealed` | pas d'endpoint GET dédié — `clueText` null tant que non révélé |

### Messages WS à gérer

| Type | Contenu | Action UI |
|---|---|---|
| `game_started` | `{durationSeconds, endsAt}` | lancer le chrono 10 min |
| `phase_started PLAYING` | `{endsAt, durationSeconds}` | idem |
| `clue_revealed` | `{puzzleId, clueText, ia?}` | afficher l'indice privé (badge "indice IA" si `ia:true`) |
| `puzzle_wrong_attempt` | `{puzzleId, order, attemptsLeft}` | "X essais restants" — **toute la room le voit** |
| `puzzle_skipped` | `{puzzleId, order, reason:"MAX_ATTEMPTS"}` | "Énigme abandonnée → suivante" |
| `puzzle_solved` | `{puzzleId, order, resolues, requises}` | "Énigme résolue ! (2/4)" |
| `chat` | `{pseudo, text}` | partage d'indices entre joueurs |
| `game_ended` | `{gameResult:"ESCAPED"|"FAILED"|"TIME_OUT"}` | écran victoire/échec + XP |

### Erreurs fréquentes à gérer

- `400 "Attendez avant de répondre à nouveau"` → cooldown 1,5 s (afficher discrètement)
- `409/400 "Cette énigme n'est pas en cours"` → refresh `/etat`
- `"Aucun indice disponible"` → quota indices IA épuisé (max 3/énigme/joueur)

---

## F. LEADERBOARD, NOTIFICATIONS, FEEDBACK, SETTINGS

| Fonction | Endpoint |
|---|---|
| Top joueurs | `GET /api/leaderboard?limit=10` → `[{id, pseudo, xp, niveau}]` ⚠️ **PAS `/users/leaderboard` (supprimé)** |
| Mon rang | `GET /api/leaderboard/rank` |
| Autour de moi | `GET /api/leaderboard/around?count=5` |
| Notifications | `GET /api/notifications`, `PUT /api/notifications/read-all` |
| Notif temps réel | WS `/ws/notifications/{userId}` → `{type:"notification", …}` |
| Feedback multijoueur | `POST /api/feedback` `{sessionId, rating, comment?}` |
| Feedback solo | `POST /api/feedback/game` `{challengeId?, rating, comment?}` |
| Mes feedbacks | `GET /api/feedback/mine` |
| Paramètres | `GET /api/settings`, `PUT /api/settings` (lightMode, etc.) |

---

## G. CHECKLIST MANAR — de A à Z

- [ ] **Auth** : register/login/logout + `credentials:"include"` sur tous les fetch + `GET /api/health` au démarrage
- [ ] **Restauration** : au login/démarrage → `GET /api/rooms/mine` (404 = aucune room) pour revenir dans la partie après refresh
- [ ] **WS notifications** : connecter après login, déconnecter au logout
- [ ] **Ville** : afficher les 3 niveaux + lieux avec `status` (AVAILABLE/LOCKED/COMPLETED) depuis `/api/city`
- [ ] **Solo** : challenges → questions → submit → écran score + XP (`xp_awarded`)
- [ ] **Création room** : formulaire game + maxPlayers + debateSeconds + fillWithBots (valider 6-10 / 3-5)
- [ ] **Lobby** : liste joueurs, prêt, invite (search `/users/search?q=`), settings hôte, start avec gestion 409
- [ ] **WS rooms** : reconnect auto + `/etat` en polling de secours (toutes les 10-15 s) + restaurer `room_state.messages` dans l'historique chat
- [ ] **Traître** : chrono par phase (`phaseEndsAt`), carte rôle privée, écran enquête, chat avec compteur 200/2s, vote avec pastilles `aVoted`, écran résultat avec rôles révélés, écran de fin `gameResult`
- [ ] **Escape** : chrono 10 min, liste 7 puzzles avec statuts, zone indices privés (révéler → `clue_revealed`), input réponse avec `attemptsLeft`, messages skip/solved, écran `ESCAPED`/`FAILED`/`TIME_OUT`
- [ ] **Spectateurs/exclus** : état lecture seule + chat isolé
- [ ] **Erreurs** : toast sur `error` WS + codes HTTP métier (403 hôte requis, 409 motif refus, 400 already_playing…)
- [ ] **Leaderboard** : top + rank + around
- [ ] **Notifications** : liste + badge non lus + WS push
- [ ] **Feedback** : formulaires solo (`/game`) et multi (`/feedback`)
- [ ] **Rejouer** : `POST /{code}/replay` après partie

---

## H. RÉCAP DES PIÈGES CLASSIQUES (à éviter)

| Piège | Solution |
|---|---|
| Utiliser `/users/leaderboard` | ❌ supprimé → `/leaderboard` |
| Attendre le rôle dans `/etat` | ❌ jamais exposé → écouter `role_assigned` privé |
| Compter le temps avec `setInterval` local | ✅ `phaseEndsAt`/`endsAt` serveur |
| Afficher la cible de vote pendant VOTE | ❌ seulement `aVoted`, cible après `vote_result` |
| Montrer les indices des autres | ❌ `clueText` null tant que non révélé, privé par joueur |
| Deviner le gagnant | ❌ attendre `game_ended.gameResult` |
| Oublier `credentials:"include"` | ✅ cookie JSESSIONID obligatoire |
| Hardcoder 3 énigmes / 90s débat | ✅ valeurs serveur : 7/3/4/10min, `debateSeconds` variable |
| Envoyer `userId`/`sessionId` dans resolve/clue | ❌ le serveur prend l'utilisateur de la session — ne pas l'envoyer |

---

## I. SANTÉ, UTILISATEURS & ADMIN

### Santé serveur

`GET /api/health` → `{status:"UP", database:"UP", ia:"disponible|indisponible"}` (503 si BDD down) — à appeler au démarrage de l'app pour détecter « backend down » avant login.

### Profils utilisateurs (`/api/users`)

| Endpoint | Usage | Réponse |
|---|---|---|
| `GET /api/users/search?q=abc` | recherche pseudo pour **inviter** en room (min 3 car.) | `[{id, pseudo, level}]` |
| `GET /api/users/{id}` | profil : **soi-même → complet**, autre → vue publique | soi : User complet · autre : `{id, pseudo, xp, niveau}` (pas d'email — RG07) |
| `PUT /api/users/{id}` | modifier SON profil `{username?, email?, lightMode?}` | jamais rôle/XP/niveau ici |

### Panneau admin (`/api/admin/*` — rôle ADMIN requis, sinon 403)

| Endpoint | Usage |
|---|---|
| `GET /api/admin/users` | liste tous les utilisateurs |
| `PUT /api/admin/users/{id}/xp` | `{xp}` — fixer l'XP |
| `PUT /api/admin/users/{id}/level` | `{level}` — fixer le niveau |
| `PUT /api/admin/users/{id}/role` | `{role}` — promouvoir/rétrograder |
| `DELETE /api/admin/users/{id}` | supprimer un utilisateur |
| `GET /api/admin/stats` | statistiques globales |
| `GET /api/admin/questions?category=&active=` + `DELETE /api/admin/questions/{id}` | liste + modération questions — **création 100% IA** (`generate-ia`, pas de POST/PUT manuel) |
| `GET /api/admin/enigmes?active=` + `DELETE /api/admin/enigmes/{id}` | liste + modération énigmes — **création 100% IA** (`generate-ia`, pas de POST/PUT manuel) |
| `GET /api/admin/feedbacks` | liste des feedbacks |
| `GET /api/admin/regles` | toutes les règles `{cle: valeur}` |
| `PUT /api/admin/regles` | `{cle: nombre}` — clés : `duree_instructions`, `duree_role_reveal`, `duree_investigation`, `duree_debat`, `duree_vote`, `duree_resultat`, `duree_escape`, `nb_enigmes_escape`, `enigmes_requises_escape`, `essais_par_enigme`, `xp_par_niveau`, `xp_pre_victoire`, `xp_victoire_suivante`, `xp_defaite`, `xp_escape_pre`, `xp_escape_suivante` |
| `GET /api/admin/ia/statut` | `{disponible:true/false}` — masquer les boutons IA si false |
| `POST /api/admin/questions/generate-ia` | `{challengeId, count?, category?}` → 201 questions créées · 400 challengeId · 503 `ia_indisponible`/`ia_aucun_resultat` |
| `POST /api/admin/enigmes/generate-ia` | `{count?}` (défaut 3, max 10) → 201 énigmes créées · 503 idem |

> **Automatique côté serveur** : toutes les 6 h, le backend complète seul les catalogues (défi < 10 questions actives, Escape < `nb_enigmes_escape + 3` énigmes) et envoie des notifications `ADMIN_MESSAGE` aux admins si l'IA est down ou qu'un mode passe sous 3/5 de moyenne (≥5 avis, 1 alerte/jour/type). L'UI admin n'a **pas** à planifier de génération — `generate-ia` = renfort ponctuel seulement. Les notifications arrivent via `GET /api/notifications` + WS `/ws/notifications/{userId}` comme pour les joueurs.

---

## J. MANQUES BACKEND DÉTECTÉS (à ajouter si nécessaire)

| Manque | Impact frontend | Action proposée |
|---|---|---|
| ~~Pas de changement de mot de passe~~ | ✅ **AJOUTÉ** : `PUT /api/me/password` | Fait |
| ~~Historique chat perdu au refresh~~ | ✅ **AJOUTÉ** : `room_state.messages` (50 derniers) | Fait |
| ~~Room active introuvable après refresh~~ | ✅ **AJOUTÉ** : `GET /api/rooms/mine` | Fait |
| ~~Reset mot de passe~~ | ✅ **AJOUTÉ** : `forgot-password` + `reset-password` (jeton 30 min, hash SHA-256, `devResetUrl` hors prod) | Fait — pas d'email, lien renvoyé en dev |
| ~~Suppression compte sans vérification~~ | ✅ **AJOUTÉ** : `DELETE /account {password}` (sauf comptes Google) | Fait |
