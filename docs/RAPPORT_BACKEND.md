# Mystery City — Rapport Backend

**Projet :** Jeu vidéo éducatif multijoueur — Jakarta EE 10 / WildFly 41 / MySQL / Maven
**Périmètre :** Backend uniquement (frontend = autre développeur)
**État :** Fonctionnel, testé (48/48 tests REST), déployé

---

## 1. Architecture

Architecture en couches, **100% Jakarta EE** (aucun framework externe interdit) :

```
REST (JAX-RS)  →  Services (CDI @ApplicationScoped)  →  DAO (JPA)  →  MySQL
WebSocket (JSR-356)  →  Mêmes services que le REST
```

| Couche | Package | Rôle |
|---|---|---|
| `rest/` | Contrôleurs JAX-RS (@Path, @GET/@POST…) | 16 resources enregistrées dans `JaxRsApplication` |
| `service/` | Logique métier CDI | 14 services spécialisés par jeu/domaine |
| `dao/` | Persistance JPA | 17 DAO, `GenericDAO<T>` mutualisé |
| `entity/` | Modèle JPA | 17 entités |
| `config/` | Config externalisable | `EnvConfig` : variables d'env prioritaires sur `.properties` |
| `websocket/` | Temps réel JSR-356 | 3 endpoints WS authentifiés par cookie |
| `security/` | Filtres + auth WS | `AuthFilter`, `AdminSecurityFilter`, `WsAuth` |
| `bean/` | État session | `UtilisateurSession` (utilisateur connecté) |
| `dto/` | Objets de transport | Requests/responses typées |

**Conformité consignes :** Jakarta EE uniquement (CDI, JPA, JAX-RS, EJB pour le planificateur, Bean Validation, JSON-B), MVC respecté, noms de fichiers = rôle exact, aucune dépendance tierce hormis `jbcrypt` (hash mots de passe) et `mysql-connector`.

---

## 2. Les jeux implémentés

### 2.1 Le Traître (multijoueur déduction sociale)

**Règles conformes au cahier des charges :**

- **Joueurs :** 6 à 10 (humains + bots IA pour compléter)
- **Rôles :** Citoyen / Détective / Traître — distribution selon le tableau D.1 (6→1T/1D/4C … 10→2T/2D/6C), **équitable** (le rôle revient à qui l'a eu le moins récemment)
- **Traître :** connaît son complice (`ally` privé), ne peut pas voter contre lui
- **Détective :** 1 enquête/round, **max 2 enquêtes/partie**, résultat `isTraitor` privé
- **Phases :** INSTRUCTIONS 20s → ROLE_REVEAL 10s → INVESTIGATION 15s → DEBAT 60/90/120s (configurable par room) → VOTE 30s → RESULT 10s
- **Chat :** 200 car. max, 1 msg/2s, spectateurs isolés
- **Vote :** pas de self-vote, pas contre le complice, modifiable, abstention possible, cible cachée pendant le vote
- **Égalités :** 1ʳᵉ consécutive → rien, 2ᵉ → aléatoire, abstention = égalité
- **Éliminés = spectateurs** (chat isolé, plus de vote, chat privé entre exclus via `spectator_chat`)
- **Victoire :** innocents si 0 traître vivant ; traîtres si T ≥ innocents
- **XP (D.8) :** 1ʳᵉ victoire / suivantes / défaite, **max 5 parties payantes/jour**, 0 pour l'IA
- **Cas particuliers :** lobby 15s → retrait, partie 30s → bot remplace, tous partis → annulation sans XP

### 2.2 Escape Room (multijoueur coopératif)

**Règles validées :**

- **Joueurs :** 3 à 5 (humains + bots IA)
- **Objectif :** résoudre **≥ 4 énigmes sur 7** pour sortir de la room
- **Essais :** **3 tentatives par énigme, partagées par l'équipe** — 3 fautes → énigme suivante automatique
- **Indices :** distribués équitablement — **chaque joueur humain a ≥ 1 indice** (complément IA + duplication en secours)
- **Temps :** 10 minutes, minuteur **côté serveur** (`phaseEndsAt` + scheduler + filet via `GET /etat`)
- **Victoire :** `ESCAPED` + XP (150 1ʳᵉ / 50 suivantes, une fois par joueur)
- **Échec :** `FAILED` (quota non atteint) ou `TIME_OUT` (10 min) → prisonniers
- **Robustesse :** catalogue BDD insuffisant → génération IA ; moins d'énigmes que le quota → refus de démarrer ; solutions multiples (`a|b|c`) + insensible casse/accents/espaces ; anti-spam 1,5 s/réponse

### 2.3 Jeux solo

- Quiz QCM par catégorie, énigmes solo, Memory (plateaux à thème), Arène (temps adaptatif)
- **Génération IA** avec double vérification + fallback BDD silencieux
- Attempts historisés, progression, déblocage de lieux

---

## 3. Modes de jeu (les 3, pour chaque jeu multijoueur)

| Mode | Endpoint | Fonctionnement |
|---|---|---|
| Créer une room | `POST /api/rooms` | `{game, maxPlayers, debateSeconds, fillWithBots}` |
| Rejoindre par lien | `POST /api/rooms/{code}/join` | Vérifs : full/expired/kicked/deja_en_partie |
| Jouer avec IA | `POST /api/rooms/ai` | `{game, totalPlayers}` → bots dès le lobby |

Ajout : `fillWithBots` via `PUT /settings` → complétion IA au démarrage (minimum requis : 6 Traître, 3 Escape).

---

## 4. API REST — routes cohérentes

Base : `/api` — 16 resources :

```
/auth (register, login, logout, oauth/google, forgot-password, reset-password)
/me (profil, password), /account (suppression avec mdp — sauf Google), /users (search, {id})
/solo (challenges, quiz, memory, enigme, arena)
/attempts, /notifications, /feedback (+ /game solo, /mine)
/rooms/{code} (join, ready, settings, start, leave, etat, vote, enquete, answer, clue…)
/leaderboard (+ /rank, /around), /city, /settings
/admin/* (users, questions, enigmes, regles, feedbacks, stats)
/health
```

**Nettoyage effectué :** doublon `/users/leaderboard` supprimé → canonique `/leaderboard` (champs identiques + `id`).

**Auth complète :** reset mot de passe (`PasswordResetToken` — hash SHA-256, usage unique, 30 min, comptes locaux uniquement ; comptes Google exclus). Pas de service email : le lien est renvoyé en `devResetUrl` hors production (`APP_ENV=production` → jamais exposé). `DELETE /account` exige `{password}` pour les comptes locaux, rien pour Google. `/api/health` → `{status, database, ia}` (503 si BDD down).

---

## 5. WebSocket temps réel

| Endpoint | Usage |
|---|---|
| `/ws/rooms/{code}` | Lobby + jeu : `ready`, `chat`, `investigate`, `vote`, `puzzle_answer`, `reveal_clue`, `leave_game` |
| `/ws/notifications/{userId}` | Notifications push (XP, niveau, invitations) |
| `/ws/leaderboard` | Classement live |

Sécurité : handshake authentifié par cookie `JSESSIONID` (`WsAuth`), un compte = une connexion par room, chat anti-spam (200 car., 1 msg/2s), rate-limit réponses énigmes (1,5 s).

---

## 6. Intelligence Artificielle

- **`ClientIA`** : multi-providers en chaîne (Gemini par défaut, extensible Grok/Claude via `ia.properties` suffixes `.2`, `.3`… ou variables d'env `IA_API_*`), circuit breaker par provider (3 échecs → 60 s cooldown), endpoint compatible OpenAI, timeout 15 s
- **`GenerateurQuestionsIA`** : quiz QCM vérifiés, énigmes solo, plateaux Memory, **énigmes Escape Room**
- **`ServiceChatIA`** : messages de débat contextuels (bots Traître), partage d'indices Escape, missions secrètes, indices IA progressifs (max 3/énigme/joueur)
- **Fallback systématique** : IA indisponible → contenu BDD, jeu jamais bloqué
- **Maintenance automatique** (`PlanificateurSalles`, toutes les 6 h à :15 via `@Schedule`) :
  - *Auto-catalogue* : chaque défi QUIZ/ENIGME sous 10 questions actives et le catalogue Escape sous `nb_enigmes_escape + 3` énigmes → l'IA complète seul (plafonds 30 questions / 10 énigmes par passage pour préserver les quotas). L'admin n'a plus à générer manuellement, seulement à modérer.
  - *Alertes admins* : notification `ADMIN_MESSAGE` aux comptes ADMIN si l'IA est indisponible ou si la note moyenne d'un mode passe sous 3/5 (≥ 5 avis) — dédoublonnée à 1 alerte/jour/type via `parametres_jeu`.
  - *Déclenchement manuel* : `POST /api/admin/maintenance` (admin uniquement) — utile pour la démo ou après un pic d'activité.
- **Bug corrigé** : `isFirstSuccess` exclut désormais la tentative en cours — l'XP est accordée correctement (la tentative ne se comptait pas elle-même comme réussite antérieure).

---

## 7. Paramètres admin (ajustables sans code)

`parametres_jeu` via `PUT /api/admin/regles` :

| Clé | Défaut | Rôle |
|---|---|---|
| `duree_instructions` … `duree_resultat` | 20/10/15/60/30/10 s | Phases Traître |
| `duree_escape` | 600 s | Escape Room |
| `nb_enigmes_escape` | 7 | Énigmes par partie |
| `enigmes_requises_escape` | 4 | Quota pour sortir |
| `essais_par_enigme` | 3 | Essais d'équipe |
| `xp_*` | 120/30/10, 150/50 | Récompenses XP |

---

## 8. Qualité et tests

- **Build :** `mvn clean package` → SUCCESS, zéro warning
- **Tests REST :** 48/48 PASS (auth, solo, rooms des 2 jeux, admin 403, logout→401)
- **Tests live :** 3 modes × 2 jeux vérifiés avec vrais joueurs + bots (rejoindre, IA, start, 7 énigmes, rôles)
- **Logging :** `java.util.logging` partout (plus de `printStackTrace`/`System.out`)
- **Pas de fichier mort** : les 15 resources enregistrées, aucun code orphelin
- **Secrets :** `ia.properties`/`oauth.properties` gitignorés — jamais commités. Config par **variables d'environnement** prioritaires (`EnvConfig`) : `IA_API_KEY[_N]`, `GOOGLE_CLIENT_*`, `APP_FRONTEND_URL`, `CORS_ALLOWED_ORIGINS` → déploiement sans fichier de secrets
- **Prêt hébergement :** SQL logging off, CORS whitelisté (plus de reflection aveugle avec credentials), cache IA borné (2000 entrées + éviction), timeouts HTTP 15 s, timers `@Schedule` persist=false

---

## 9. Points forts pour la démo

1. **Zéro crash possible** : IA indisponible → fallback BDD ; catalogue vide → génération IA ; quota impossible → refus clair
2. **Aucun joueur spectateur** : chaque humain a ≥ 1 indice (Escape), rôles équitables (Traître)
3. **Minuteur serveur blindé** : scheduler + vérification à chaque `GET /etat` (survit aux restarts)
4. **Configurable à chaud** : durées, XP, quotas via l'admin
5. **Auto-gestion** : catalogue complété par l'IA sans intervention, alertes admins automatiques (IA down, notes en baisse)
6. **Architecture propre** : séparation REST/service/DAO stricte, aucune logique dans les ressources
7. **Chat spectateur** : éliminés restent connectés, chat isolé entre eux via `spectator_chat`, voient le chat public
8. **Config hébergement** : variables d'env prioritaires (`EnvConfig`), CORS whitelist, cache borné, SQL logging off
