# Mystery City — Tâches Administrateur (backend → frontend)

> Espace **séparé** du joueur. **Chaque** endpoint `/api/admin/*` exige le rôle `ADMIN`
> (vérifié côté serveur : `@RolesAllowed("ADMIN")` + `AdminSecurityFilter` → **403** sinon).
> Base : `http://localhost:8080/mystery-city/api` — cookie `JSESSIONID` obligatoire (`credentials:"include"`).

---

## 1. Tableau de bord

| Tâche | Endpoint | Données retournées |
|---|---|---|
| Vue générale de la plateforme | `GET /api/admin/stats` | `totalUsers`, `totalQuestions`, `totalSessions`, `totalAttempts`, `totalFeedbacks`, `averageRatingSolo`, `averageRatingCollective`, `partiesAujourdhui`, `tentativesAujourdhui`, `tentativesReussiesAujourdhui`, `tauxReussiteSolo`, `tauxReussiteEscape` |

→ Cartes KPI : joueurs, parties aujourd'hui, taux de réussite solo/Escape, note moyenne.

> **Alertes automatiques** : le serveur envoie une notification `ADMIN_MESSAGE` aux comptes ADMIN (via `GET /api/notifications`, comme les joueurs) quand l'IA est indisponible ou qu'un mode de jeu passe sous 3/5 de moyenne — 1 alerte max/jour/type. L'admin n'a rien à surveiller manuellement.

## 2. Gestion des utilisateurs & scores

| Tâche | Endpoint | Corps / Effet |
|---|---|---|
| Liste des joueurs | `GET /api/admin/users` | Tous les users (id, pseudo, email, xp, niveau, rôle…) |
| Consulter les scores | `GET /api/leaderboard?limit=50` | Top XP — accessible à tout user connecté |
| Modifier le score (XP) | `PUT /api/admin/users/{id}/xp` | `{xp: 500}` → fixe `totalXp` |
| Modifier le niveau | `PUT /api/admin/users/{id}/level` | `{level: 3}` |
| Changer le rôle | `PUT /api/admin/users/{id}/role` | `{role:"USER"\|"ADMIN"}` ⚠️ dernier admin ne doit pas se rétrograder |
| Supprimer un compte | `DELETE /api/admin/users/{id}` | 204 — irréversible |

## 3. Gestion des questions — **100% par IA**

L'admin ne saisit **jamais** de question manuellement : l'IA génère, vérifie et enregistre tout automatiquement.

> **Automatique** : le serveur complète seul le catalogue toutes les 6 h — tout défi QUIZ/ÉNIGME descendant sous 10 questions actives est regarni par l'IA, sans action admin. La génération manuelle ci-dessous sert de **renfort ponctuel** (pics d'activité, nouveau défi).

| Tâche | Endpoint | Détails |
|---|---|---|
| Lister | `GET /api/admin/questions?category=&active=` | Filtres optionnels (`CULTURE`, `SCIENCES`, `PROGRAMMATION`, `PAYS_DRAPEAUX`) |
| **Générer par IA** | `POST /api/admin/questions/generate-ia` | `{challengeId*, count?(≤20), category?}` → 201 questions persistées · 503 `ia_indisponible`/`ia_aucun_resultat` |
| Modérer | `DELETE /api/admin/questions/{id}` | **Soft delete** (`active=false`) → 204 — pour retirer une question IA défectueuse |
| État IA | `GET /api/admin/ia/statut` | `{disponible:true\|false}` → afficher/masquer les boutons IA |

⚠️ `challengeId` **obligatoire** à la génération (une question appartient à un défi).
IDs des défis : `GET /api/solo/challenges?location=BIBLIOTHEQUE` (locations : `BIBLIOTHEQUE`, `FORET`, `LABORATOIRE`, `ARENE`).
Pas de POST/PUT manuel : la création et la modification sont réservées à l'IA.

## 4. Gestion des énigmes (catalogue Escape Room) — **100% par IA**

Même principe : l'IA génère énoncé + solution + indice automatiquement, l'admin choisit juste le nombre.

> **Automatique** : le serveur maintient le catalogue ≥ `nb_enigmes_escape + 3` énigmes actives toutes les 6 h. La génération manuelle sert de renfort ponctuel.

| Tâche | Endpoint | Détails |
|---|---|---|
| Lister | `GET /api/admin/enigmes?active=` | Catalogue complet |
| **Générer par IA** | `POST /api/admin/enigmes/generate-ia` | `{count?(≤10, défaut 3)}` → 201 énigmes persistées · 503 `ia_indisponible`/`ia_aucun_resultat` |
| Modérer | `DELETE /api/admin/enigmes/{id}` | Soft delete → 204 — pour retirer une énigme IA défectueuse |

Pas de POST/PUT manuel : la création et la modification sont réservées à l'IA.

## 5. Règles & paramètres de notation

| Tâche | Endpoint | Détails |
|---|---|---|
| Consulter toutes les règles | `GET /api/admin/regles` | `{cle: valeur}` — 16 clés |
| Modifier | `PUT /api/admin/regles` | `{cle: nombre}` — seules les clés connues sont acceptées, effet **immédiat** sur les prochaines parties |

Clés disponibles :

| Clé | Défaut | Rôle |
|---|---|---|
| `duree_instructions` | 20 s | Intro rôles (Traître) |
| `duree_role_reveal` | 10 s | Révélation rôles |
| `duree_investigation` | 15 s | Phase enquête |
| `duree_debat` | 60 s | Débat (aussi `debateSeconds` 60/90/120 par room) |
| `duree_vote` | 30 s | Vote |
| `duree_resultat` | 10 s | Résultat |
| `duree_escape` | 600 s | Escape Room : 10 min |
| `nb_enigmes_escape` | 7 | Énigmes par partie Escape |
| `enigmes_requises_escape` | 4 | Min résolues pour sortir |
| `essais_par_enigme` | 3 | Essais d'équipe par énigme |
| `xp_par_niveau` | 100 | Base calcul niveau |
| `xp_pre_victoire` / `xp_victoire_suivante` | 120 / 30 | XP Traître |
| `xp_defaite` | 10 | XP défaite Traître |
| `xp_escape_pre` / `xp_escape_suivante` | 150 / 50 | XP Escape |

## 6. Feedbacks & avis joueurs

| Tâche | Endpoint | Détails |
|---|---|---|
| Liste des avis | `GET /api/admin/feedbacks` | Tous les feedbacks (solo + multijoueur, note, commentaire, session) |
| Notes moyennes | `GET /api/admin/stats` | `averageRatingSolo`, `averageRatingCollective` |

## 7. Statistiques d'activité

| Tâche | Endpoint | Détails |
|---|---|---|
| Compteurs globaux | `GET /api/admin/stats` | joueurs, questions, sessions, tentatives, feedbacks |
| Activité du jour | idem | `partiesAujourdhui`, `tentativesAujourdhui`, taux de réussite |
| Performance Escape | idem | `tauxReussiteEscape` (ESCAPED / terminées) |

---

## Codes HTTP à gérer côté admin

| Code | Cas |
|---|---|
| 200/201/204 | Succès (201 = création, 204 = suppression) |
| 400 | `{erreur:"..."}` — champ requis, `challengeId` invalide, valeur hors bornes |
| 401 | Non connecté → renvoyer au login |
| **403** | **Pas admin** → ne jamais afficher l'espace admin ; si un USER y accède, le serveur refuse tout |
| 404 | Ressource introuvable (user/question/énigme `{id}`) |
| 409 | Conflit (ex : email déjà pris sur certaines routes) |
| 503 | `ia_indisponible` / `ia_aucun_resultat` → proposer réessai ou saisie manuelle |

## Règles d'UI recommandées

- **Vérifier le rôle avant d'afficher le menu admin** : `GET /api/me` → `role==="ADMIN"` ; ne jamais se fier au frontend pour la sécurité (le serveur re-vérifie à chaque appel).
- Après chaque mutation (POST/PUT/DELETE) → recharger la liste concernée.
- Les suppressions questions/énigmes sont des **soft deletes** (`active=false`) : proposer un filtre « actifs/inactifs » plutôt qu'une suppression définitive.
- Les boutons « Générer par IA » : appeler `GET /admin/ia/statut` d'abord ; gérer le 503 avec message clair + compteur `count` limité (questions ≤20, énigmes ≤10).
