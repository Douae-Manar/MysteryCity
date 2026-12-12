-- ============================================================================
-- schema.sql — Création de la base Mystery City (6 tables)
-- ============================================================================
-- Travail COMMUN des deux développeurs (voir Cahier des charges §13).
-- SGBD : MySQL 8+. Charset utf8mb4 pour bien gérer les accents (français).
--
-- Convention de nommage :
--   - tables au pluriel ou singulier ? -> singulier (users est l'exception
--     historique, les autres tables sont au singulier).
--   - clés primaires : id_<table>
--   - clés étrangères : id_<table_référencée>
--   - contraintes nommées pour faciliter le debug
-- ============================================================================

CREATE DATABASE IF NOT EXISTS mysterycity
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;
USE mysterycity;

-- ---------------------------------------------------------------------------
-- 1) users — Comptes des joueurs et administrateurs (Membre 1 gère le CRUD,
--    Membre 2 lit pour récupérer le joueur connecté et son XP).
-- ---------------------------------------------------------------------------
CREATE TABLE users (
    id_user         BIGINT AUTO_INCREMENT PRIMARY KEY,
    username        VARCHAR(50)  NOT NULL,
    email           VARCHAR(120) NOT NULL,
    password_hash   VARCHAR(255) NULL,                -- format PBKDF2: iter:saltHex:hashHex (NULL si OAuth)
    google_id       VARCHAR(64)  NULL,                -- identifiant Google (OAuth), NULL si compte classique
    facebook_id     VARCHAR(64)  NULL,                -- identifiant Facebook (OAuth), NULL si compte classique
    role            VARCHAR(10)  NOT NULL DEFAULT 'PLAYER',  -- PLAYER ou ADMIN (RG10)
    total_xp        INT          NOT NULL DEFAULT 0,
    created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_users_email UNIQUE (email),          -- RG11 : email unique
    CONSTRAINT uk_users_google UNIQUE (google_id),     -- un compte Google = un utilisateur
    CONSTRAINT uk_users_facebook UNIQUE (facebook_id), -- un compte Facebook = un utilisateur
    CONSTRAINT chk_users_role CHECK (role IN ('PLAYER','ADMIN'))
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------------
-- 2) challenges — Les étapes de la ville (Bibliothèque, Forêt, Labo, Arène).
--    Membre 1 gère le CRUD (admin), Membre 2 lit (findAllActive, findById).
-- ---------------------------------------------------------------------------
CREATE TABLE challenges (
    id_challenge    BIGINT AUTO_INCREMENT PRIMARY KEY,
    title           VARCHAR(100)  NOT NULL,
    description     TEXT           NULL,
    type            VARCHAR(10)    NOT NULL,          -- QUIZ, MEMORY, LOGIC, ARENA
    difficulty      VARCHAR(20)    NOT NULL DEFAULT 'FACILE',
    order_index     INT            NOT NULL,          -- ordre de la ville (1,2,3,4)
    xp_reward       INT            NOT NULL DEFAULT 0,-- 50, 70, 100, 120
    is_active       BOOLEAN        NOT NULL DEFAULT TRUE,  -- RG04
    CONSTRAINT chk_challenges_type       CHECK (type       IN ('QUIZ','MEMORY','LOGIC','ARENA')),
    CONSTRAINT chk_challenges_difficulty CHECK (difficulty IN ('FACILE','MOYENNE','DIFFICILE')),
    CONSTRAINT uk_challenges_order      UNIQUE (order_index)
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------------
-- 3) questions — Questions du quiz et énigmes du défi logique.
--    Membre 2 lit (sans la bonne réponse), Membre 1 gère le CRUD.
--    correct_option n'est JAMAIS envoyé au navigateur (RG02).
--
--    widget_type (Membre 2) : type de composant visuel à afficher.
--       RADIO     — QCM (Bibliothèque, Arène)
--       NUMPAD    — pavé numérique cliquable
--       YESNO     — gros boutons Oui / Non
--       SEQUENCE  — glisser-déposer pour ordonner une suite
--       TEXT      — champ texte libre (par défaut)
--    Permet d'éviter le banal "5 champs texte" et de rendre les énigmes
--    interactives et créatives (cahier des charges §8 : ergonomie).
-- ---------------------------------------------------------------------------
CREATE TABLE questions (
    id_question     BIGINT AUTO_INCREMENT PRIMARY KEY,
    id_challenge    BIGINT NOT NULL,
    question_text   TEXT         NOT NULL,
    option_a        VARCHAR(255) NULL,                -- NULL pour le défi logique (saisie libre)
    option_b        VARCHAR(255) NULL,
    option_c        VARCHAR(255) NULL,
    option_d        VARCHAR(255) NULL,
    -- Pour un QCM : A, B, C, D. Pour le défi logique : la réponse attendue.
    correct_option  VARCHAR(255) NOT NULL,
    widget_type     VARCHAR(10)  NOT NULL DEFAULT 'TEXT',
    points          INT          NOT NULL DEFAULT 20, -- 20 par question (max 100)
    CONSTRAINT fk_questions_challenge
        FOREIGN KEY (id_challenge) REFERENCES challenges(id_challenge)
        ON DELETE CASCADE,
    CONSTRAINT chk_questions_points CHECK (points BETWEEN 0 AND 100),
    CONSTRAINT chk_questions_widget CHECK (widget_type IN ('RADIO','NUMPAD','YESNO','SEQUENCE','TEXT'))
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------------
-- 4) attempts — Chaque tentative d'un joueur sur un défi.
--    RG03 : une tentative = un joueur + un défi.
--    Membre 2 (AttemptDAO) insère ici à chaque partie terminée.
-- ---------------------------------------------------------------------------
CREATE TABLE attempts (
    id_attempt      BIGINT AUTO_INCREMENT PRIMARY KEY,
    id_user         BIGINT NOT NULL,
    id_challenge    BIGINT NOT NULL,
    score           INT NOT NULL,                     -- 0 à 100
    success         BOOLEAN NOT NULL DEFAULT FALSE,   -- true si score >= seuil
    xp_earned       INT     NOT NULL DEFAULT 0,       -- 0 si déjà réussi avant (RG06)
    completed_at    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_attempts_user
        FOREIGN KEY (id_user) REFERENCES users(id_user) ON DELETE CASCADE,
    CONSTRAINT fk_attempts_challenge
        FOREIGN KEY (id_challenge) REFERENCES challenges(id_challenge) ON DELETE RESTRICT,
    CONSTRAINT chk_attempts_score CHECK (score BETWEEN 0 AND 100)
) ENGINE=InnoDB;

-- Index pour l'historique par joueur (perf, voir Cahier §8)
CREATE INDEX idx_attempts_user ON attempts(id_user, completed_at DESC);

-- ---------------------------------------------------------------------------
-- 5) attempt_answers — Réponse donnée à chaque question d'une tentative.
--    Permet l'historique détaillé (BF13, géré par Membre 1 pour le profil).
--    Membre 2 (AttemptDAO.saveAnswer) insère ici.
-- ---------------------------------------------------------------------------
CREATE TABLE attempt_answers (
    id_answer       BIGINT AUTO_INCREMENT PRIMARY KEY,
    id_attempt      BIGINT NOT NULL,
    id_question     BIGINT NOT NULL,
    selected_option VARCHAR(255),                    -- A/B/C/D pour quiz, valeur saisie pour logique
    is_correct      BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT fk_answers_attempt
        FOREIGN KEY (id_attempt) REFERENCES attempts(id_attempt) ON DELETE CASCADE,
    CONSTRAINT fk_answers_question
        FOREIGN KEY (id_question) REFERENCES questions(id_question) ON DELETE CASCADE
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------------
-- 6) progression — État d'une étape pour un joueur.
--    status : LOCKED, AVAILABLE, COMPLETED.
--    reward_given : empêche d'attribuer les XP deux fois (RG06).
--    Membre 2 (ProgressionDAO + ProgressionService) est propriétaire.
-- ---------------------------------------------------------------------------
CREATE TABLE progression (
    id_user         BIGINT NOT NULL,
    id_challenge    BIGINT NOT NULL,
    status          VARCHAR(12) NOT NULL DEFAULT 'LOCKED',  -- LOCKED/AVAILABLE/COMPLETED
    best_score      INT NOT NULL DEFAULT 0,
    reward_given    BOOLEAN NOT NULL DEFAULT FALSE,
    PRIMARY KEY (id_user, id_challenge),
    CONSTRAINT fk_progression_user
        FOREIGN KEY (id_user) REFERENCES users(id_user) ON DELETE CASCADE,
    CONSTRAINT fk_progression_challenge
        FOREIGN KEY (id_challenge) REFERENCES challenges(id_challenge) ON DELETE CASCADE,
    CONSTRAINT chk_progression_status CHECK (status IN ('LOCKED','AVAILABLE','COMPLETED'))
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------------
-- 7) notifications — Notifications système pour les utilisateurs (mode visiteur)
--    Permet d'afficher des informations importantes (nouveau défi, maintenance, etc.)
-- ---------------------------------------------------------------------------
CREATE TABLE notifications (
    id_notification BIGINT AUTO_INCREMENT PRIMARY KEY,
    type            VARCHAR(50)  NOT NULL,  -- INFO, SUCCESS, WARNING, ERROR
    title           VARCHAR(200) NOT NULL,
    message         TEXT         NOT NULL,
    is_active       BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at      DATETIME     NULL,       -- date d'expiration (NULL = jamais)
    CONSTRAINT chk_notifications_type CHECK (type IN ('INFO','SUCCESS','WARNING','ERROR'))
) ENGINE=InnoDB;

-- Index pour récupérer les notifications actives
CREATE INDEX idx_notifications_active ON notifications(is_active, created_at DESC);

-- ---------------------------------------------------------------------------
-- 8) feedbacks — Feedback des visiteurs (sans connexion requise)
--    Permet aux visiteurs de laisser un avis sur le jeu sans compte
-- ---------------------------------------------------------------------------
CREATE TABLE feedbacks (
    id_feedback      BIGINT AUTO_INCREMENT PRIMARY KEY,
    visitor_name    VARCHAR(100) NULL,          -- nom optionnel
    visitor_email   VARCHAR(120) NULL,          -- email optionnel
    category        VARCHAR(50)  NOT NULL,      -- BUG, SUGGESTION, GENERAL
    rating          INT          NULL,          -- note de 1 à 5
    message         TEXT         NOT NULL,
    ip_address      VARCHAR(45)   NULL,         -- IP du visiteur
    created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_feedbacks_rating CHECK (rating IS NULL OR rating BETWEEN 1 AND 5),
    CONSTRAINT chk_feedbacks_category CHECK (category IN ('BUG','SUGGESTION','GENERAL'))
) ENGINE=InnoDB;

-- Index pour filtrer les feedbacks par date
CREATE INDEX idx_feedbacks_date ON feedbacks(created_at DESC);

-- ============================================================================
-- Fin du script schema.sql
-- ============================================================================
