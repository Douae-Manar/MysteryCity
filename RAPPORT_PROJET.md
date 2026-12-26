# Rapport de Projet

**Filière :** Ingénierie Logicielle

**Plateforme de jeu éducatif multijoueur "MysteryCity"**
*Système de jeu sérieux, de quiz et d'évasion collaborative en temps réel*

**Réalisé par :**
- NOM PRENOM 1
- NOM PRENOM 2

**Encadré par :**
Pr. [Nom de l'encadrant]

**Année Universitaire :** 2025–2026

---

## Table des matières

- Résumé
- Remerciements
- Chapitre 1 — Introduction Générale
  - 1.1 Contexte et justification du projet
  - 1.2 Problématique générale
  - 1.3 Objectifs du projet
  - 1.4 Méthodologie de travail
- Chapitre 2 — Étude Spécifique
  - 2.1 Analyse des besoins
  - 2.2 Analyse technique détaillée
  - 2.3 Architecture technique
  - 2.4 Conception générale
- Chapitre 3 — Implémentation
  - 3.1 Environnement de développement
  - 3.2 Réalisation technique
  - 3.3 Difficultés rencontrées
- Chapitre 4 — Conclusion et Perspectives
- Bibliographie

---

## Résumé

MysteryCity est une plateforme web de jeu éducatif et de divertissement développée en architecture full-stack moderne. Elle propose une cité virtuelle en 3D que le joueur explore en Relevant des défis de différentes natures : quiz de culture générale, memory, recherche d'objets cachés, énigmes logiques, arène chronométrée, ainsi que deux modes multijoueur en temps réel — « Le Traître » (déduction sociale) et « Escape Room » (coopération d'équipe). La plateforme intègre un système de progression par expérience et niveaux, un classement mondial, un centre de notifications temps réel et un back-office d'administration complet. Côté intelligence artificielle, un générateur de contenu assisté par API produit automatiquement des questions, des énigmes, des indices et des objets de jeu, avec repli sur un catalogue validé par l'administrateur. Le backend repose sur Java 21 et Jakarta EE déployé sur WildFly, avec une API REST sémantique et des WebSockets pour le temps réel ; le frontend utilise React, TypeScript et Three.js pour le rendu 3D, avec communication vocale WebRTC pair-à-pair entre joueurs.

---

## Remerciements

Je souhaite remercier mon encadrant pour son suivi et ses conseils tout au long de ce projet, ainsi que mes camarades pour leur aide et leurs retours sur les tests.

---

# Chapitre 1 — Introduction Générale

## 1.1 Contexte et justification du projet

La gamification est devenue un levier pédagogique reconnu : intégrer des mécaniques de jeu (points, niveaux, défis, compétition) dans des contextes d'apprentissage ou de divertissement augmente significativement l'engagement et la motivation des utilisateurs. Parallèlement, les technologies web modernes — WebSockets, WebRTC, rendu 3D dans le navigateur, API d'intelligence artificielle — permettent aujourd'hui de créer des expériences interactives riches sans installation, accessibles depuis n'importe quel navigateur.

MysteryCity s'inscrit dans cette tendance en proposant une plateforme de jeu sérieux où la progression dans une cité virtuelle débloque des défis de culture générale et de logique. Le projet vise à démontrer qu'un jeu multijoueur temps réel complet — avec salons, chat, vocal et bots — peut être construit avec une architecture propre, une API REST bien conçue et une séparation nette des responsabilités, le tout dans un contexte académique de développement full-stack.

## 1.2 Problématique générale

Les applications de quiz et de jeux éducatifs existantes souffrent souvent de plusieurs limitations : monotonie des interfaces, absence de dimension sociale, contenu statique et répétitif, et faible engagement à long terme. À l'inverse, les jeux multijoueurs temps réel exigent une synchronisation complexe entre clients, une gestion rigoureuse des états de partie et des mécanismes de sécurité contre les triches et les abus.

La problématique du projet est donc double : comment concevoir une plateforme de jeu engageante et variée (plusieurs mécaniques de jeu, progression persistante, compétition) tout en garantissant la fiabilité du temps réel, la sécurité des échanges et la maintenabilité d'une codebase full-stack importante ?

## 1.3 Objectifs du projet

### 1.3.1 Objectif général

Développer une plateforme web de jeu éducatif multijoueur complète et fonctionnelle, de l'authentification à la partie jouée, avec une architecture full-stack modulaire, une API REST propre et des fonctionnalités temps réel (chat, vocal, synchronisation de jeu).

### 1.3.2 Objectifs spécifiques

- Mettre en place un système d'authentification multi-fournisseur (email/mot de passe, Google, Facebook) avec gestion de session sécurisée et protection anti brute-force ;
- Développer une cité virtuelle 3D explorable, avec progression persistante par zones et défis ;
- Implémenter plusieurs types de jeux solo : quiz à choix multiples, memory, objets cachés et énigmes ;
- Implémenter des modes multijoueurs temps réel : « Le Traître » (déduction sociale avec bots), « Escape Room » (énigmes coopératives) et l'Arène (défis chronométrés) ;
- Intégrer une communication temps réel : chat texte, vocal WebRTC pair-à-pair, notifications instantanées ;
- Fournir un générateur de contenu par intelligence artificielle avec repli sur catalogue administrable ;
- Offrir un système de progression (XP, niveaux, déblocage), un classement et un back-office d'administration ;
- Garantir la qualité du code : architecture en couches, DTO pour l'API, absence de code mort, routes REST sémantiques.

## 1.4 Méthodologie de travail

Le projet a suivi une démarche en trois phases :

1. **Analyse et conception** : étude des besoins, choix de la stack technique, conception de l'architecture en couches et du modèle de données (entités, relations, machines à états des parties) ;
2. **Développement itératif** : implémentation par modules (authentification, jeux solo, multijoueur, IA, administration), chaque module étant testé en conditions réelles avant de passer au suivant ;
3. **Finalisation et optimisation** : refactoring (DTO, API REST sémantique, factorisation), audit du code, nettoyage, tests de non-régression et déploiement.

Le développement s'est appuyé sur Git pour le versioning, avec des itérations courtes et des vérifications continues (compilation, tests de fumée sur l'API, build frontend).

---

# Chapitre 2 — Étude Spécifique

## 2.1 Analyse des besoins

### 2.1.1 Besoins utilisateurs identifiés

**Le joueur** attend une expérience de jeu fluide et motivante : inscription simple (classique ou réseaux sociaux), progression visible, défis variés, classement pour la compétition, notifications utiles et possibilité de jouer seul ou en groupe.

**L'administrateur** a besoin de superviser la plateforme : gérer les comptes et leurs blocages, modérer le contenu généré par IA, ajuster les paramètres de jeu (durées, XP, quotas), consulter les statistiques globales et gérer le catalogue de contenu.

**Le système de jeu** exige une synchronisation temps réel fiable entre tous les joueurs d'un salon, une gestion d'état de partie côté serveur (source de vérité), et des mécanismes anti-abus (rate limiting, anti-spam, verrous pessimistes).

### 2.1.2 Exigences fonctionnelles

- **Authentification** : inscription, connexion email/pseudo, OAuth Google et Facebook, mot de passe oublié/réinitialisation, déconnexion ;
- **Cité et progression** : exploration d'une carte de zones, déblocage séquentiel des défis, suivi par défi (disponible, en cours, terminé), XP et niveaux ;
- **Jeux solo** : quiz à choix multiples (avec indices de difficulté), memory (paires), objets cachés (recherche + puzzle), énigmes (saisie de réponse) ;
- **Multijoueur** : création/rejoissance de salons par code, salle d'attente avec préparation, démarrage avec bots de comblement, chat texte, vocal WebRTC, spectateurs ;
- **Le Traître** : attribution secrète des rôles (Citoyen, Détective, Traître), phases INVESTIGATION/DEBATE/VOTE, enquêtes, votes avec gestion des égalités, victoire par camp ;
- **Escape Room** : énigmes coopératives avec indices partiels et quota, essais partagés par l'équipe, résolution par énigme, victoire/échec collectif ;
- **Arène** : défis chronométrés en solo ou salon ;
- **Temps réel** : notifications persistées et diffusées en WebSocket, chat de salle, signaling vocal, leaderboard en direct ;
- **Administration** : CRUD utilisateurs, questions, énigmes, objets cachés, paramètres de jeu, statistiques, blocages, modération du contenu IA ;
- **Contenu IA** : génération de questions, énigmes, indices et objets à la volée, cache anti-répétition, validation admin.

### 2.1.3 Exigences non fonctionnelles

- **Sécurité** : mots de passe hachés, comparaison en temps constant, anti brute-force (throttle par IP et par compte), protection session-fixation, vérification CSRF sur OAuth, autorisation par rôle (admin), jamais d'exposition des entités JPA ni des champs sensibles (DTO) ;
- **Performance** : requêtes bornées (LIMIT), COUNT SQL directs, cache mémoire pour le contenu IA, rate limiting sur chat et signaux WebRTC ;
- **Fiabilité** : verrous pessimistes sur les transitions d'état, idempotence des soumissions, filets de sécurité (timeouts, transitions par minuteur) ;
- **Maintenabilité** : architecture en couches (REST → Service → DAO → BDD), commentaires de rôle sur les fonctions, API REST sémantique (ressources, verbes HTTP, codes de statut) ;
- **Compatibilité** : API REST consommable par SPA, CORS configuré, WebSocket avec authentification par session.

## 2.2 Analyse technique détaillée

### 2.2.1 Technologies sélectionnées

| Couche | Technologie | Justification |
|---|---|---|
| Backend | Java 21, Jakarta EE (JAX-RS), CDI | Standard industriel, typage fort, écosystème mature |
| Serveur d'apps | WildFly 41 | Serveur Jakarta EE complet (REST, WebSocket, JTA, sécurité) |
| Base de données | MySQL 8 | Fiabilité, performances, large adoption |
| Persistance | JPA/Hibernate + DAO | Mapping objet-relationnel, requêtes nommées |
| Temps réel | WebSocket (JSR 356) + WebRTC | Push serveur→client, vocal P2P sans serveur média |
| Frontend | React 19, TypeScript, Vite | SPA moderne, typage, build rapide |
| UI | Tailwind CSS 4, Framer Motion, Lucide | Design responsive, animations |
| 3D | Three.js / React Three Fiber | Rendu 3D dans le navigateur (cité) |
| IA | API compatible OpenAI (Gemini) | Génération de contenu multilingue |
| Auth externe | OAuth2 Google / Facebook | Réduction des frictions d'inscription |
| Build | Maven (WAR), npm/Vite | Gestion des dépendances, packaging standard |

### 2.2.2 API REST sémantique

L'API suit les principes REST : les URI désignent des ressources (jamais de verbe), les verbes HTTP portent l'opération (GET lecture, POST création, PUT remplacement, PATCH modification partielle, DELETE suppression), et les codes de statut reflètent le résultat (200, 201, 400, 401, 403, 404). Les ressources exposent des **DTO** (records Java) filtrés plutôt que les entités JPA, garantissant qu'aucun champ sensible (mot de passe, identifiants OAuth, graphe de relations) ne sort de l'API.

### 2.2.3 Temps réel et communication

Deux canaux coexistent :
- **REST** pour les actions ponctuelles (soumettre une réponse, rejoindre un salon, marquer une notification lue) ;
- **WebSocket** (`/ws/salle/{code}`, `/ws/notifications/{userId}`, `/ws/leaderboard`) pour le flux continu : états de partie, chat, signaux vocaux WebRTC (offre/réponse/ICE candidat), leaderboard en direct.

Le vocal utilise WebRTC pair-à-pair : le serveur ne fait que le *signaling* (relai des messages de négociation), les flux audio passent directement entre navigateurs.

## 2.3 Architecture technique

### 2.3.1 Architecture logicielle

L'application est organisée en **couches** :

1. **Présentation** : ressources REST (endpoints JAX-RS), filtres (CORS, authentification, sécurité admin), WebSockets ;
2. **Services** : logique métier (parties, progression, génération IA, planification des salons) ;
3. **Persistance** : DAO (accès aux données), entités JPA ;
4. **Données** : MySQL.

Un **bus d'événements** (`WsEventBus`) découple la couche service de la couche WebSocket : les services publient des événements (notification, changement d'état) que les listeners websocket diffusent aux clients connectés — avec livraison locale en repli si le bus est indisponible.

### 2.3.2 Flux d'une requête type

1. Le client React appelle l'API REST (ou se connecte au WebSocket de salle) ;
2. Les filtres vérifient la session/l'authentification et les autorisations ;
3. La ressource REST valide les paramètres, délègue au service métier et retourne un DTO ;
4. Le service applique les règles de jeu, persiste via les DAO et publie les événements ;
5. Les WebSockets diffusent les mises à jour aux joueurs concernés.

### 2.3.3 Modèle de données

Les entités principales : `User`, `Progression`, `Challenge`, `Question`, `Enigme`, `EscapePuzzle`, `EscapeClue`, `ObjetCacheItem`, `GameSession`, `SessionPlayer`, `TraitorRound`, `TraitorVote`, `Attempt`, `AttemptAnswer`, `ChatMessage`, `Notification`, `Feedback`, `BlocageAdmin`, `DeblocageAdmin`, `LoginThrottleEntry`, `PasswordResetToken`, `ParametreJeu`. Les relations sont modélisées en JPA avec sérialisation JSON contrôlée (les relations ne sont jamais exposées pour éviter les fuites et les cycles).

## 2.4 Conception générale

### 2.4.1 Choix de conception structurants

- **DTO plutôt qu'entités** : chaque endpoint REST retourne une vue plate et sûre de la donnée ;
- **REST sémantique** : ressources et verbes HTTP corrects, PATCH pour les modifications partielles, DELETE pour les retraits ;
- **Serveur = source de vérité** : l'état des parties, les scores et les résultats sont calculés côté serveur ; le client n'est qu'un affichage ;
- **Machines à états** : les phases de partie (INSTRUCTIONS → ROLE_REVEAL → INVESTIGATION → DEBATE → VOTE → RESULT) et les statuts de progression sont explicites et persistés ;
- **Génération IA avec repli** : le contenu frais vient de l'IA, mais un catalogue BDD validé par l'admin garantit la continuité en cas d'indisponibilité ;
- **Bots de comblement** : les salons peuvent être complétés par des joueurs IA pour garantir une expérience jouable même seul.

### 2.4.2 Machines à états des parties

- **Salon** : LOBBY → COUNTDOWN → IN_GAME → FINISHED/EXPIRED ;
- **Le Traître** : phases alternées enquête/débat/vote par round, exclusions successives jusqu'à victoire d'un camp ;
- **Escape Room** : énigmes séquentielles, quota d'indices, fin par évasion ou épuisement du temps ;
- **Progression** : LOCKED → AVAILABLE → IN_PROGRESS → COMPLETED par défi.

---

# Chapitre 3 — Implémentation

## 3.1 Environnement de développement

### 3.1.1 Outils et technologies

- **IDE** : Windsurf / VS Code ;
- **Backend** : JDK 21, Apache Maven (packaging WAR), WildFly 41.0.1 (serveur Jakarta EE) ;
- **Base de données** : MySQL 8, script d'initialisation et migrations SQL versionnées ;
- **Frontend** : Node.js, Vite, React 19, TypeScript, Tailwind CSS 4 ;
- **Versioning** : Git + GitHub ;
- **API IA** : fournisseur compatible OpenAI (Gemini), clés configurables par variables d'environnement/propriétés.

### 3.1.2 Configuration technique

- Backend packagé en `mysterycity.war` déployé dans WildFly ;
- Configuration externalisée : `ia.properties`, `oauth.properties`, paramètres de jeu en base (`ParametreJeu`) modifiables par l'admin sans redéploiement ;
- Frontend React consommant l'API REST et les WebSockets, proxy Vite en développement.

## 3.2 Réalisation technique

### 3.2.1 Modules développés

**Authentification et comptes**
- Inscription avec pseudo/email/mot de passe, validation et hachage sécurisé ;
- Connexion par email ou pseudo, OAuth Google et Facebook (flux Authorization Code + état anti-CSRF) ;
- Mot de passe oublié : jeton de réinitialisation à durée limitée, réponse anti-énumération ;
- Sessions HTTP partagées avec les WebSockets (mapping session → userId), renouvellement d'ID après login (anti session-fixation), throttle anti brute-force par IP et par compte ;
- Suppression de compte avec purge ordonnée des données liées.

**Cité et progression**
- Carte de la cité avec zones/défis affichés selon leur statut (verrouillé, disponible, en cours, terminé) ;
- Déblocage séquentiel des défis, suivi par défi, calcul de statut sans persistance pour les non-démarrés ;
- Système d'XP et de niveaux, notifications de montée de niveau, déblocage du défi suivant.

**Jeux solo**
- **Quiz** : questions à choix multiples par catégorie et difficulté, soumission par question, score, tentative persistée, génération IA avec cache anti-répétition et repli BDD ;
- **Memory** : plateau de paires à thème, score composite (paires + rapidité), validation de cohérence ;
- **Objets cachés** : recherche d'objets emoji sur plateau + puzzle reconstitué, score mixte ;
- **Énigmes** : questions à réponse libre avec indices progressifs et aide IA.

**Multijoueur temps réel**
- Salons par code : création (humains ou vs IA), rejoindre, état partagé, prêt/lancement, départ automatique avec compte à rebours, transfert d'hôte, grâce de 15 s avant retrait ;
- **Le Traître** : rôles secrets (Citoyen/Détective/Traître), carte commune « Le Sceau », enquêtes par round, débat avec bots IA, votes avec gestion des égalités (re-vote), éliminations, conditions de victoire par camp ;
- **Escape Room** : énigmes coopératives, indices fixes + indices IA contextuels (quota par joueur), essais partagés (3 fautes → énigme suivante), chat d'équipe, victoire/échec ;
- **Arène** : défis chronométrés ;
- **Communication** : chat texte avec rate limit, vocal WebRTC P2P (signaling via WebSocket), spectateurs, anti-flood des candidats ICE.

**Intelligence artificielle**
- Générateur multi-provider (clés Gemini/OpenAI-compatibles, fallback) ;
- Génération de quiz, énigmes, indices, objets cachés et cartes du Traître ;
- Cache en mémoire anti-répétition (bornes de taille), contenu IA marqué « non curé » jusqu'à validation admin ;
- Bots joueurs : conversation contextuelle (lecture des derniers messages), votes, enquêtes, réactions de chat — sans jamais révéler leur rôle.

**Notifications et social**
- Notifications métier persistées (défis, XP, niveau, fin de partie) + diffusion WebSocket instantanée ;
- Centre de notifications : liste, non-lues, marquage lu (PATCH), tout marquer lu ;
- Leaderboard : classement global avec fenêtre autour du joueur, mise à jour temps réel.

**Administration**
- CRUD utilisateurs (activation, blocage, modification, XP), consultation des parties par utilisateur ;
- Gestion du contenu : questions, énigmes, objets cachés, modération des contenus IA (« pending ») ;
- Paramètres de jeu modifiables (durées de phases, XP, quotas, délais) appliqués à chaud ;
- Statistiques globales : parties jouées, taux de réussite par famille de jeu,victoires par camp ;
- Alertes système et blocages admin prioritaires.

### 3.2.2 Interface utilisateur

Le frontend est une **SPA React/TypeScript** avec Tailwind CSS, animations Framer Motion et rendu 3D Three.js pour la cité. Pages principales :

| Page | Fonction |
|---|---|
| Login / Register | Connexion classique + OAuth, inscription |
| City | Cité 3D explorable, zones et défis avec statuts |
| Quiz / Memory / Logic | Interfaces de jeu solo avec score et feedback |
| Multiplayer / JoinRoom | Salons, liste des joueurs, chat, vocal, états de partie |
| Arena | Défis chronométrés |
| Leaderboard | Classement global et position du joueur |
| Notifications | Centre de notifications |
| Settings | Préférences du compte |
| Admin | Back-office complet (utilisateurs, contenu, stats, règles) |

## 3.3 Difficultés rencontrées

### 3.3.1 Problèmes techniques

- **Synchronisation multijoueur** : maintenir un état de partie cohérent entre plusieurs clients avec latence variable ;
- **WebRTC en pratique** : traversée NAT, candidats ICE en rafale, reconnexions ;
- **Concurrence serveur** : transitions de phase concurrentes (minuteur + polling client), votes simultanés ;
- **Contenu IA non fiable** : réponses mal formées, hallucinations, indisponibilité du fournisseur ;
- **Abus et spam** : flood de messages, soumissions répétées, brute-force de connexion ;
- **Fuites de données** : exposition accidentelle de champs sensibles ou de cycles JSON via les entités JPA.

### 3.3.2 Solutions adoptées

- **Verrous pessimistes** (`@Lock(PESSIMISTIC_WRITE)`) sur les transitions d'état critiques ;
- **Filets de sécurité** : transitions par minuteur côté serveur, état interrogeable par `GET /state`, clôture anticipée quand le dernier vote attendu arrive ;
- **Anti-flood** : rate limit chat (1 msg / 2 s), plafond des candidats ICE, throttle login par IP et compte ;
- **Validation stricte du contenu IA** : parsing robuste, bornes de taille, cache anti-répétition, statut « non curé » jusqu'à validation admin, repli catalogue BDD ;
- **DTO + sérialisation contrôlée** : aucune entité JPA ni champ sensible n'est exposé ; les relations sont `@JsonbTransient` ;
- **Comparaison en temps constant** pour les secrets, timing uniforme sur le login.

### 3.3.3 Compromis réalisés

- Le vocal est pair-à-pair (pas de serveur média) : simple et peu coûteux, mais dépend du réseau des clients ;
- Les bots ont une mémoire limitée (derniers messages) pour rester réactifs ;
- Le contenu IA est généré à la demande avec cache plutôt que pré-généré massivement ;
- L'arène et certains modes partagent des mécanismes de notation simplifiés par rapport à un jeu dédié.

---

# Chapitre 4 — Conclusion et Perspectives

## 4.1 Bilan du projet

### 4.1.1 Objectifs atteints

MysteryCity est une plateforme full-stack complète et fonctionnelle : authentification multi-fournisseur sécurisée, cité 3D avec progression persistante, cinq mécaniques de jeu (quiz, memory, objets cachés, énigmes, arène), deux modes multijoueurs temps réel avec bots (Le Traître, Escape Room), communication vocale WebRTC, notifications temps réel, classement, back-office admin et génération de contenu par IA avec repli. L'API est propre (107 endpoints, aucun doublon, sémantique REST), le code est organisé en couches et documenté par des commentaires de rôle.

### 4.1.2 Apports principaux

- **Technique** : architecture Resource → Service → DAO propre, DTO pour l'API, bus d'événements découplant services et WebSockets, machines à états persistées ;
- **Fonctionnelle** : variété des mécaniques de jeu dans une même plateforme, multijoueur complet (salons, chat, vocal, bots) ;
- **Pédagogique** : gamification (XP, niveaux, déblocage, classement) appliquée à des contenus éducatifs générés et validés.

### 4.1.3 Limites identifiées

- Le vocal WebRTC dépend de la connectivité des clients (pas de TURN server dédié) ;
- Le contenu IA peut nécessiter une modération humaine régulière ;
- La cité 3D est visuellement fonctionnelle mais perfectible ;
- Pas de tests unitaires automatisés exhaustifs ; scalabilité non testée au-delà d'un usage modéré.

## 4.2 Perspectives futures

### 4.2.1 Évolutions possibles

- Ajout d'un serveur TURN pour fiabiliser le vocal en conditions réelles ;
- Pré-génération et validation en masse du contenu IA ;
- Nouveaux modes de jeu et nouvelles zones de la cité ;
- Application mobile (PWA ou native) ;
- Tests automatisés (unitaires backend, E2E frontend).

### 4.2.2 Recherches ultérieures

- Évaluation de l'impact de la gamification sur la motivation et la rétention ;
- Personnalisation des questions selon le niveau et l'historique du joueur ;
- Modération automatisée du contenu IA.

### 4.2.3 Applications potentielles

- Plateforme de quiz en entreprise ou en formation continue ;
- Outil de team-building (Escape Room, Traître) ;
- Support de cours interactif pour enseignants.

---

## Bibliographie

[1] Jakarta EE Documentation, Eclipse Foundation, 2024. https://jakarta.ee/
[2] WildFly Documentation, Red Hat, 2024. https://www.wildfly.org/
[3] MySQL 8.0 Reference Manual, Oracle Corporation, 2024. https://dev.mysql.com/doc/
[4] React Documentation, Meta, 2024. https://react.dev/
[5] Vite Documentation, VoidZero, 2024. https://vite.dev/
[6] Three.js Documentation, three.js, 2024. https://threejs.org/docs/
[7] Tailwind CSS Documentation, Tailwind Labs, 2024. https://tailwindcss.com/docs
[8] WebRTC API, MDN Web Docs, 2024. https://developer.mozilla.org/en-US/docs/Web/API/WebRTC_API
[9] Jakarta WebSocket Documentation, Eclipse Foundation, 2024.
[10] Gemini API / OpenAI-compatible APIs, Google / OpenAI, 2024.
