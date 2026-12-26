# FICHE DE VALIDATION ET EVALUATION — Mini Projet

**Développement Web JEE**

## 1. IDENTIFICATION DU PROJET

| Champ | Valeur |
|---|---|
| **Intitulé du projet** | MysteryCity — Plateforme de jeu éducatif multijoueur temps réel |
| **Filière** | IL S3 — 2026-2027 |
| **Encadrant(e)** | LAASSEM BRAHIM |

**Membres du groupe**

| | Nom & Prénom | N° |
|---|---|---|
| Étudiant 1 | ___________________________ | __________ |
| Étudiant 2 | ___________________________ | __________ |
| Étudiant 3 | ___________________________ | __________ |

## 2. DESCRIPTION DU PROJET

**Public cible :** Étudiants et jeunes joueurs (grand public), ainsi que les administrateurs de la plateforme.

MysteryCity est une plateforme web de jeu éducatif : le joueur explore une cité virtuelle en 3D et relève des défis (quiz, memory, objets cachés, énigmes, arène), seul ou en multijoueur temps réel (« Le Traître », « Escape Room ») avec chat et vocal. La progression (XP, niveaux, déblocage des zones) et le classement motivent l'engagement. Un module d'administration permet de gérer les comptes, le contenu et les paramètres de jeu, et une IA génère du contenu (questions, énigmes, indices) avec repli sur catalogue validé.

## 3. STACK TECHNIQUE UTILISÉE

| Couche | Technologie |
|---|---|
| **Langages front-end** | TypeScript, React 19, HTML/CSS (Tailwind CSS 4) |
| **Back-end** | Java 21, Jakarta EE (JAX-RS REST, CDI, WebSocket JSR 356), déployé sur WildFly 41 — packaging WAR via Maven |
| **Base de données** | MySQL 8 |
| **Outils / Hébergement** | Maven, Node.js, Vite, Git/GitHub, WildFly (serveur d'apps Java EE) |
| **Autres outils / librairies** | Three.js / React Three Fiber (rendu 3D), Framer Motion, WebRTC (vocal P2P), API IA compatible OpenAI (Gemini), OAuth2 Google |

## 4. FONCTIONNALITÉS DÉVELOPPÉES

- Authentification multi-fournisseur : email/mot de passe + OAuth Google
- Mot de passe oublié / réinitialisation sécurisé (jeton à durée limitée)
- Cité virtuelle 3D explorable avec zones et défis
- Système de progression : XP, niveaux, déblocage séquentiel des défis
- Quiz à choix multiples (catégories, difficultés, indices)
- Memory (paires) avec score de rapidité
- Objets cachés : recherche + puzzle reconstitué
- Énigmes à réponse libre avec indices progressifs
- Arène : défis chronométrés
- Multijoueur temps réel : salons par code, salle d'attente, bots de comblement
- « Le Traître » : rôles secrets, enquêtes, débat, votes avec égalités
- « Escape Room » : énigmes coopératives, indices IA, essais partagés
- Chat texte temps réel + vocal WebRTC pair-à-pair
- Notifications persistées + diffusion instantanée WebSocket
- Classement mondial avec position du joueur et mise à jour live
- Génération de contenu par IA (questions, énigmes, indices) + cache anti-répétition
- Back-office admin : utilisateurs, contenu, paramètres de jeu, statistiques, blocages
- API REST sémantique avec DTO (aucune entité exposée)

**Fonctionnalités NON réalisées (et raisons) :**

- Application mobile native — non prévue dans le périmètre (le responsive web suffit)
- Serveur TURN dédié pour le vocal WebRTC — complexité d'infrastructure ; le P2P couvre les usages courants
- Tests unitaires exhaustifs — priorité donnée aux tests de fumée fonctionnels en conditions réelles

## 5. BASE DE DONNÉES

| Champ | Valeur |
|---|---|
| **Nom de la base** | `mysterycity` |
| **Nombre de tables** | 22 (19 dans le script SQL + 3 créées automatiquement par JPA/Hibernate) |
| **Tables principales** | `users`, `progression`, `challenges`, `questions`, `enigmes`, `escape_puzzles`, `escape_clues`, `attempts`, `attempt_answers`, `game_sessions`, `session_players`, `traitor_rounds`, `traitor_votes`, `notifications`, `feedbacks`, `parametres_jeu`, `login_throttle`, `password_reset_tokens`, `objets_cache` |

## 6. SÉCURITÉ & BONNES PRATIQUES

| Mesure | Appliquée |
|---|---|
| ☐ JWT | ✗ — sessions HTTP + authentification WebSocket dédiée |
| ☑ **Sessions** | Sessions Jakarta EE partagées HTTP/WebSocket, ID renouvelé après login (anti session-fixation) |
| ☑ **Hashage mots de passe** | Hash sécurisé + comparaison en temps constant (anti timing) |
| ☑ **Validation formulaires** | Validation côté client et serveur (bornes, formats, types) |
| ☑ **Cookies** | Cookie de session HttpOnly ; CORS restreint aux origines autorisées |
| ☑ **Autres** | Anti brute-force (throttle par IP + compte), état anti-CSRF OAuth, filtre d'autorisation admin, DTO (champs sensibles jamais exposés), rate limiting chat/WebRTC, verrous pessimistes anti-concurrence |

## 7. LIVRABLES REMIS

- ☑ Code source
- ☑ Archive ZIP
- ☑ Dépôt GitHub
- ☑ Script SQL (`database/mysterycity.sql` + migration)
- ☑ Fichier README

**URL démo :** ___________________________
**Vidéo démo :** ___________________________

## 8. DIFFICULTÉS

- **Synchronisation multijoueur** : cohérence de l'état de partie entre clients à latence variable → résolu par serveur source de vérité + verrous pessimistes + transitions par minuteur ;
- **WebRTC** : traversée NAT et rafales de candidats ICE → signaling via WebSocket + anti-flood ;
- **Contenu IA non fiable** : réponses mal formées/indisponibilité → parsing strict, cache anti-répétition, statut « non curé », repli catalogue BDD ;
- **Abus** : flood chat, brute-force → rate limiting et throttle ;
- **Fuites de données** : exposition d'entités JPA → DTO systématiques + `@JsonbTransient` sur les relations.

## 10. GRILLE D'ÉVALUATION

*(À compléter par l'encadrant)*

| Critère | Coeff. | Note /20 | Observations |
|---|---|---|---|
| Fonctionnalité / Interface utilisateur | ×3 | | |
| Qualité du code (structure, commentaires) | ×3 | | |
| Base de données (conception, requêtes) | ×2 | | |
| Sécurité | ×2 | | |
| Livrables (rapport, diagrammes, code sources) | ×1 | | |
| Demo en ligne | ×4 | | |
| **Total** | | **NOTE FINALE PONDÉRÉE / 20** | |

## 11. COMMENTAIRES GÉNÉRAUX DE L'ENCADRANT

_________________________________________________________________

**Signature de l'encadrant :** LAASSEM BRAHIM
**Date :** __________
