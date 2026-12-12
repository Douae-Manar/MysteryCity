# 🏰 Mystery City — Projet Jakarta EE (Membre 2)

Plateforme web de mini-jeux développée avec **Jakarta EE 10** (WildFly 41 +
MySQL + Maven + IntelliJ IDEA Ultimate).

> Projet dans le cadre du module **Développement Web JEE** — ENSIASD.

---

## 📋 Sommaire

1. [Périmètre du livrable (Membre 2)](#-périmètre-du-livrable-membre-2)
2. [Architecture MVC en couches](#-architecture-mvc-en-couches)
3. [Structure du projet Maven](#-structure-du-projet-maven)
4. [Concepts JEE utilisés (lien avec le cours)](#-concepts-jee-utilisés-lien-avec-le-cours)
5. [Installation et déploiement sur WildFly](#-installation-et-déploiement-sur-wildfly)
6. [Comptes de test](#-comptes-de-test)
7. [Scénarios couverts (SC05 à SC12)](#-scénarios-couverts-sc05-à-sc12)
8. [Ce qui reste à faire (Membre 1)](#-ce-qui-reste-à-faire-membre-1)
9. [Conventions de code](#-conventions-de-code)

---

## 🎯 Périmètre du livrable (Membre 2)

Ce dépôt contient **toute la partie backend du Membre 2** + les éléments
**communs** nécessaires à l'intégration avec le Membre 1.

### Fonctionnalités livrées (BF06 → BF12)

| BF    | Fonctionnalité              | Statut |
|-------|-----------------------------|--------|
| BF06  | Quiz (Bibliothèque)         | ✅ Complet |
| BF07  | Memory (Forêt)              | ✅ Complet |
| BF08  | Défi logique (Laboratoire)  | ✅ Complet |
| BF09  | Arène chronométrée          | ⚠️ Données en base, écran à brancher |
| BF10  | Calcul des scores et XP     | ✅ Complet (côté serveur uniquement) |
| BF11  | Progression / déblocage     | ✅ Complet (RG05, RG06) |
| BF12  | Page de résultat            | ✅ Complet |

### Composants livrés

- **Modèle** (JPA) : `User`, `Challenge`, `Question`, `Attempt`,
  `AttemptAnswer`, `Progression`, `LeaderboardEntry`
- **DAO** : `ChallengeDAO`, `QuestionDAO`, `AttemptDAO`,
  `ProgressionDAO`, `UserDAO` (stub), `LeaderboardDAO` (stub complet)
- **Services** : `QuizService`, `MemoryService`, `LogicService`,
  `ProgressionService` (avec `@Transactional`)
- **Servlets** : `ChallengeServlet`, `QuizServlet`, `MemoryServlet`,
  `LogicServlet`, `ResultServlet` + `ServletHelper`
- **Filtres** : `AuthFilter`, `AdminFilter`, `EncodingFilter` (partagés avec M1)
- **Util** : `PasswordUtil` (PBKDF2), `GameResult` (DTO)
- **Vues JSP** : `challenges.jsp`, `quiz.jsp`, `memory.jsp`, `logic.jsp`,
  `result.jsp`, `header.jsp`, `footer.jsp`, pages d'erreur 403/404/500,
  `index.jsp` (accueil publique)
- **JavaScript** : `quiz.js`, `memory.js` (jeu complet), `logic.js`
- **CSS** : `global.css`, `challenges.css`, `quiz.css`, `memory.css`,
  `logic.css`, `result.css`
- **Bonus** : API REST JAX-RS (`/api/leaderboard`) — cours Partie 6
- **Base** : `schema.sql` (6 tables), `data.sql` (3 étapes + 10 questions +
  1 admin + 3 joueurs de test)

---

## 🏛️ Architecture MVC en couches

Référence : cahier des charges §12.

```
Navigateur (HTML/CSS/JS)
       │  HTTP
       ▼
┌─────────────────────────────────────────┐
│  Filtres : EncodingFilter → AuthFilter  │  (jakarta.servlet.Filter)
│            → AdminFilter (/admin/*)     │
└─────────────────────────────────────────┘
       │
       ▼
┌─────────────────────────────────────────┐
│  Servlets (Contrôleurs)                 │  (jakarta.servlet.http.HttpServlet)
│  ChallengeServlet, QuizServlet, ...     │  @WebServlet("/quiz") etc.
└─────────────────────────────────────────┘
       │  appelle
       ▼
┌─────────────────────────────────────────┐
│  Services (Métier)                      │  (CDI @ApplicationScoped)
│  QuizService, MemoryService,            │  @Transactional pour les écritures
│  LogicService, ProgressionService       │
└─────────────────────────────────────────┘
       │  utilise
       ▼
┌─────────────────────────────────────────┐
│  DAO (Accès aux données)                │  (CDI + JPA @PersistenceContext)
│  ChallengeDAO, QuestionDAO, ...         │  EntityManager injecté par WildFly
└─────────────────────────────────────────┘
       │  JPQL
       ▼
┌─────────────────────────────────────────┐
│  MySQL (Persistance) — java:/MysqlDS    │  Datasource JNDI gérée par WildFly
└─────────────────────────────────────────┘
       ▲
       │  forward + setAttribute
┌──────┴──────────────────────────────────┐
│  Vues JSP (JSTL + EL)                   │  /WEB-INF/views/games/...
│  quiz.jsp, memory.jsp, result.jsp...    │
└─────────────────────────────────────────┘
```

---

## 📁 Structure du projet Maven

```
MysteryCity/
├── pom.xml                              # Maven : WAR, Jakarta EE 10, Java 21
├── database/
│   ├── schema.sql                       # 6 tables + FK
│   └── data.sql                         # Étapes, questions, admin, joueurs
└── src/main/
    ├── java/com/mysterycity/
    │   ├── enums/                       # ChallengeType, ...
    │   ├── model/                       # Entités JPA
    │   ├── dao/                         # AbstractDAO + 6 DAO
    │   ├── service/                     # 4 services métier
    │   ├── servlet/                     # 5 Servlets + ServletHelper
    │   ├── filter/                      # 3 filtres (Auth, Admin, Encoding)
    │   ├── util/                        # PasswordUtil, GameResult
    │   └── rest/                        # Bonus JAX-RS (LeaderboardResource)
    ├── resources/
    │   └── META-INF/persistence.xml     # JPA + datasource java:/MysqlDS
    └── webapp/
        ├── index.jsp                    # Accueil publique
        ├── assets/
        │   ├── css/                     # 6 fichiers CSS
        │   └── js/                      # quiz.js, memory.js, logic.js
        └── WEB-INF/
            ├── web.xml                  # Pages d'erreur + session
            ├── jboss-web.xml            # Contexte /mysterycity + datasource
            ├── beans.xml                # Activation CDI
            └── views/
                ├── header.jsp, footer.jsp
                ├── games/               # challenges, quiz, memory, logic
                ├── results/             # result
                └── errors/              # 403, 404, 500
```

---

## 🎓 Concepts JEE utilisés (lien avec le cours)

| Cours | Concept | Où dans le projet |
|-------|---------|-------------------|
| Partie 1 | **Servlets** (`@WebServlet`, `doGet/doPost`, cycle de vie) | `servlet/*.java` |
| Partie 1 | **Maven** (pom.xml, scope `provided`) | `pom.xml` |
| Partie 2 | **JSP, JSTL, EL** (`c:forEach`, `c:choose`, `${...}`) | `webapp/WEB-INF/views/` |
| Partie 2 | **MVC** (Servlet contrôleur, JSP vue, JavaBean modèle) | Architecture complète |
| Partie 3 | **Forward** (`RequestDispatcher.forward`) | Toutes les Servlets |
| Partie 3 | **Pattern PRG** (Post-Redirect-Get) | `QuizServlet`, `LogicServlet` |
| Partie 4 | **JavaBean** (Serializable, getters/setters) | `model/*.java` |
| Partie 4 | **HttpSession** (`setAttribute`, `changeSessionId`) | `AuthFilter` |
| Partie 4 | **Sécurité** (HttpOnly, Secure, timeout, PBKDF2) | `web.xml`, `PasswordUtil` |
| Partie 5 | **CDI** (`@Inject`, `@ApplicationScoped`, `beans.xml`) | Tous les DAO et Services |
| Partie 5 | **JPA** (`@Entity`, `@PersistenceContext`, JPQL) | `model/`, `dao/` |
| Partie 5 | **@Transactional** (transactions JTA) | `ProgressionService.recordAttempt` |
| Partie 6 | **JAX-RS** (`@Path`, `@GET`, `@Produces`, `Response`) | `rest/LeaderboardResource` |
| Partie 6 | **JSON** via JSON-B (sérialisation automatique) | `/api/leaderboard` |

---

## 🚀 Installation et déploiement sur WildFly

### Prérequis

- **JDK 21 LTS** (cf. cours Partie 1)
- **WildFly 41.0.1.Final** — extrait dans `C:\wildfly` (Windows) ou `/opt/wildfly` (Linux)
- **MySQL 8** + Connector/J installé comme module WildFly
- **IntelliJ IDEA Ultimate** (pour le support Jakarta EE)
- **Maven** (intégré à IntelliJ)

### Étapes

1. **Cloner** le projet et l'ouvrir dans IntelliJ (Maven détecte `pom.xml`).

2. **Créer la base MySQL** :
   ```bash
   mysql -u root -p < database/schema.sql
   mysql -u root -p < database/data.sql
   ```

3. **Installer le driver MySQL dans WildFly** (une seule fois) :
   - Télécharger `mysql-connector-j-8.4.0.jar`
   - Dans la console WildFly (http://localhost:9990) :
     `Configuration → Subsystems → Datasources → Drivers → Add`
   - Nom : `mysql`, module : `com.mysql`

4. **Créer la datasource** dans WildFly :
   - Name : `MysqlDS`
   - JNDI : `java:/MysqlDS`
   - Driver : `mysql`
   - URL : `jdbc:mysql://localhost:3306/mysterycity`
   - User / password selon ta config MySQL

5. **Configurer IntelliJ** :
   - Run → Edit Configurations → + → WildFly Server → Local
   - Deployment : `mysterycity:war exploded`
   - URL : `http://localhost:8080/mysterycity/`

6. **Démarrer WildFly** puis **Run** dans IntelliJ.

7. **Tester** : http://localhost:8080/mysterycity/

---

## 🔑 Comptes de test

Le fichier `data.sql` crée automatiquement ces comptes :

| Email                        | Mot de passe | Rôle   | XP  | Niveau |
|------------------------------|--------------|--------|-----|--------|
| `admin@mysterycity.local`    | `admin123`   | ADMIN  | 0   | 1      |
| `ali@mysterycity.local`      | `player123`  | PLAYER | 220 | 4      |
| `sara@mysterycity.local`     | `player123`  | PLAYER | 120 | 3      |
| `yassine@mysterycity.local`  | `player123`  | PLAYER | 50  | 2      |

Les mots de passe sont hachés en **PBKDF2-HMAC-SHA256** (65536 itérations).
Le script qui les a générés est dans `/home/z/my-project/scripts/generate_pbkdf2.py`.

---

## ✅ Scénarios couverts (SC05 à SC12)

| Scénario | Description                                | Statut |
|----------|--------------------------------------------|--------|
| SC05     | Quiz réussi (1ère fois) — XP attribués     | ✅      |
| SC06     | Quiz échoué — étape suivante verrouillée   | ✅      |
| SC07     | Rejouer une étape réussie — pas de nouvel XP (RG06) | ✅ |
| SC08     | Étape verrouillée — redirection + message   | ✅      |
| SC09     | Memory — contrôle de cohérence serveur      | ✅      |
| SC10     | Énigme — normalisation espaces/casse/nombre | ✅      |
| SC11     | Abandon — aucune tentative enregistrée     | ✅ (par construction) |
| SC12     | Session expirée — redirection /login        | ✅ (timeout 30 min) |

---

## 📝 Ce qui reste à faire (Membre 1)

D'après le document de répartition des tâches :

- **BF01-BF03** : Inscription, connexion, déconnexion
  - `RegisterServlet`, `LoginServlet`, `LogoutServlet`, `AuthService`
  - Vues `auth/login.jsp`, `auth/register.jsp`
- **BF04** : Profil — `ProfileServlet`, `profile.jsp` (utilise `AttemptDAO.findByUser`)
- **BF05** : Accueil joueur — `HomeServlet`, `home.jsp` (utilise
  `ProgressionService.getProgressions` fourni)
- **BF13** : Historique des tentatives (utilise `AttemptDAO.findByUser`)
- **BF14** : Classement — `LeaderboardServlet`, `leaderboard.jsp`
  (la `LeaderboardDAO` est déjà fournie)
- **BF15-BF18** : Administration
  - `AdminDashboardServlet`, `AdminChallengeServlet`, `AdminQuestionServlet`
  - `AdminService` + écritures `create/update/delete/setActive` dans
    `ChallengeDAO` et `QuestionDAO` (signatures commentées dans le code)

### Points d'intégration déjà préparés

- L'attribut de session est **`loggedUser`** (cf. conventions §14.3).
- `ProgressionService.getProgressions(user)` est prêt pour `home.jsp`.
- `AttemptDAO.findByUser(userId)` est prêt pour `profile.jsp`.
- Les URLs sont fixées : `/login`, `/register`, `/home`, `/challenges`,
  `/quiz`, `/memory`, `/logic`, `/result`, `/leaderboard`, `/admin`.

---

## 📐 Conventions de code

- **Commentaires** : chaque classe et méthode publique est commentée en
  français, avec référence au cours (Partie 1 à 6) et au cahier des charges
  (BFxx, RGxx, SCxx) quand pertinent.
- **Nommage** : camelCase pour les méthodes/variables, PascalCase pour les
  classes, UPPER_SNAKE pour les constantes.
- **Transactions** : toutes les écritures en base passent par une méthode
  `@Transactional` (le conteneur CDI/WildFly gère le commit/rollback).
- **Sécurité** :
  - Jamais de `correct_option` envoyé au navigateur (RG02).
  - Les mots de passe sont hachés en PBKDF2 (RG11).
  - Les filtres `AuthFilter` et `AdminFilter` protègent les pages privées.
  - Le cookie `JSESSIONID` est `HttpOnly` (anti-XSS).
- **Performance** :
  - `JOIN FETCH` dans les requêtes JPQL pour éviter le N+1 problem.
  - `@ApplicationScoped` sur les DAO et Services (une seule instance partagée).
  - Index en base sur `(id_user, completed_at)` pour l'historique.

---

## 🧪 Tester l'API REST (bonus JAX-RS)

```bash
# Récupérer le classement en JSON
curl http://localhost:8080/mysterycity/api/leaderboard?limit=10
```

Réponse attendue :
```json
[
  {"rank":1,"userId":2,"username":"ali","totalXp":220,"level":4,"completedStages":3},
  {"rank":2,"userId":3,"username":"sara","totalXp":120,"level":3,"completedStages":2},
  {"rank":3,"userId":4,"username":"yassine","totalXp":50,"level":2,"completedStages":1}
]
```

---

**Bonne aventure dans Mystery City ! 🏰**
