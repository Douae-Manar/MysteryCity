-- ============================================================================
-- mysterycity.sql — Schéma complet de la base de données Mystery City
-- ============================================================================
-- Version : 1.0 (17 tables - cohérent avec les entités JPA entity/)
-- SGBD : MySQL 8+
-- Charset : utf8mb4 pour les accents français
-- ============================================================================

CREATE DATABASE IF NOT EXISTS mysterycity
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;
USE mysterycity;

-- ---------------------------------------------------------------------------
-- 1) users — Comptes des joueurs et administrateurs
-- ---------------------------------------------------------------------------
CREATE TABLE users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(50) NOT NULL UNIQUE,
    email VARCHAR(100) NOT NULL UNIQUE,
    password VARCHAR(255) NOT NULL,
    provider VARCHAR(20) NULL,
    provider_id VARCHAR(255) NULL,
    google_id VARCHAR(64) NULL UNIQUE,
    facebook_id VARCHAR(64) NULL UNIQUE,
    role VARCHAR(20) NOT NULL DEFAULT 'USER',
    total_xp INT NOT NULL DEFAULT 0,
    level INT NOT NULL DEFAULT 1,
    completed_challenges INT NOT NULL DEFAULT 0,
    total_attempts INT NOT NULL DEFAULT 0,
    correct_answers INT NOT NULL DEFAULT 0,
    current_streak INT NOT NULL DEFAULT 0,
    max_streak INT NOT NULL DEFAULT 0,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NULL,
    last_login DATETIME NULL,
    light_mode BOOLEAN NOT NULL DEFAULT FALSE
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------------
-- 2) challenges — Les étapes de la ville
-- ---------------------------------------------------------------------------
CREATE TABLE challenges (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    title VARCHAR(200) NOT NULL,
    description VARCHAR(1000) NULL,
    type VARCHAR(50) NOT NULL,
    location VARCHAR(50) NOT NULL,
    level INT NOT NULL,
    xp_reward INT NOT NULL DEFAULT 10,
    time_limit INT NOT NULL,
    min_players INT NOT NULL DEFAULT 1,
    max_players INT NOT NULL DEFAULT 1,
    sort_order INT NOT NULL DEFAULT 0,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NULL
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------------
-- 3) questions — Questions des défis
-- ---------------------------------------------------------------------------
CREATE TABLE questions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    challenge_id BIGINT NOT NULL,
    question_text TEXT NOT NULL,
    category VARCHAR(50) NOT NULL,
    difficulty VARCHAR(20) NOT NULL DEFAULT 'MEDIUM',
    points INT NOT NULL DEFAULT 10,
    sort_order INT NOT NULL DEFAULT 0,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    option_a VARCHAR(500) NOT NULL,
    option_b VARCHAR(500) NOT NULL,
    option_c VARCHAR(500) NOT NULL,
    option_d VARCHAR(500) NOT NULL,
    correct_answer VARCHAR(255) NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NULL,
    FOREIGN KEY (challenge_id) REFERENCES challenges(id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------------
-- 4) attempts — Tentatives des joueurs
-- ---------------------------------------------------------------------------
CREATE TABLE attempts (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    challenge_id BIGINT NOT NULL,
    score INT NOT NULL DEFAULT 0,
    xp_earned INT NOT NULL DEFAULT 0,
    correct_answers INT NOT NULL DEFAULT 0,
    total_questions INT NOT NULL DEFAULT 0,
    time_taken INT NOT NULL DEFAULT 0,
    completed BOOLEAN NOT NULL DEFAULT FALSE,
    passed BOOLEAN NOT NULL DEFAULT FALSE,
    started_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at DATETIME NULL,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    FOREIGN KEY (challenge_id) REFERENCES challenges(id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------------
-- 5) attempt_answers — Réponses aux questions
-- ---------------------------------------------------------------------------
CREATE TABLE attempt_answers (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    attempt_id BIGINT NOT NULL,
    question_id BIGINT NOT NULL,
    user_answer TEXT NOT NULL,
    correct_answer VARCHAR(255) NOT NULL,
    is_correct BOOLEAN NOT NULL DEFAULT FALSE,
    points_earned INT NOT NULL DEFAULT 0,
    time_taken INT NULL,
    answered_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (attempt_id) REFERENCES attempts(id) ON DELETE CASCADE,
    FOREIGN KEY (question_id) REFERENCES questions(id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------------
-- 6) progression — Progression des joueurs
-- ---------------------------------------------------------------------------
CREATE TABLE progression (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    location VARCHAR(50) NOT NULL,
    challenge_id BIGINT NULL,
    unlocked BOOLEAN NOT NULL DEFAULT FALSE,
    completed_challenges INT NOT NULL DEFAULT 0,
    total_challenges INT NOT NULL DEFAULT 0,
    location_xp INT NOT NULL DEFAULT 0,
    stars INT NOT NULL DEFAULT 0,
    status VARCHAR(20) NOT NULL DEFAULT 'LOCKED',
    best_score INT NOT NULL DEFAULT 0,
    reward_given BOOLEAN NOT NULL DEFAULT FALSE,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NULL,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    FOREIGN KEY (challenge_id) REFERENCES challenges(id) ON DELETE SET NULL
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------------
-- 7) notifications — Notifications système
-- ---------------------------------------------------------------------------
CREATE TABLE notifications (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    type VARCHAR(50) NOT NULL,
    title VARCHAR(200) NOT NULL,
    message TEXT NULL,
    action_url VARCHAR(500) NULL,
    is_read BOOLEAN NOT NULL DEFAULT FALSE,
    read_at DATETIME NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------------
-- 8) feedbacks — Feedback des joueurs
-- ---------------------------------------------------------------------------
CREATE TABLE feedbacks (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    feedback_type VARCHAR(50) NOT NULL,
    game_mode VARCHAR(50) NOT NULL,
    rating INT NOT NULL,
    comment TEXT NULL,
    session_id BIGINT NULL,
    is_public BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------------
-- 9) enigmes — Énigmes du Laboratoire
-- ---------------------------------------------------------------------------
CREATE TABLE enigmes (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    challenge_id BIGINT NOT NULL,
    title VARCHAR(200) NOT NULL,
    description TEXT NULL,
    hint TEXT NULL,
    answer TEXT NOT NULL,
    sort_order INT NOT NULL DEFAULT 0,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (challenge_id) REFERENCES challenges(id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------------
-- 10) escape_clues — Indices Escape Room
-- ---------------------------------------------------------------------------
CREATE TABLE escape_clues (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    escape_puzzle_id BIGINT NOT NULL,
    text TEXT NOT NULL,
    sort_order INT NOT NULL DEFAULT 0,
    FOREIGN KEY (escape_puzzle_id) REFERENCES escape_puzzles(id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------------
-- 11) escape_puzzles — Puzzles Escape Room
-- ---------------------------------------------------------------------------
CREATE TABLE escape_puzzles (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    game_session_id BIGINT NOT NULL,
    title VARCHAR(200) NOT NULL,
    description TEXT NULL,
    solution TEXT NOT NULL,
    sort_order INT NOT NULL DEFAULT 0,
    FOREIGN KEY (game_session_id) REFERENCES game_sessions(id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------------
-- 12) game_sessions — Sessions de jeu multijoueur
-- ---------------------------------------------------------------------------
CREATE TABLE game_sessions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    room_name VARCHAR(100) NOT NULL UNIQUE,
    game_type VARCHAR(50) NOT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'WAITING',
    max_players INT NOT NULL DEFAULT 10,
    current_phase VARCHAR(50) NULL,
    started_at DATETIME NULL,
    ended_at DATETIME NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NULL
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------------
-- 13) parametre_jeu — Paramètres du jeu
-- ---------------------------------------------------------------------------
CREATE TABLE parametre_jeu (
    cle VARCHAR(100) PRIMARY KEY,
    valeur VARCHAR(255) NOT NULL,
    description TEXT NULL,
    updated_at DATETIME NULL
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------------
-- 14) password_reset_tokens — Tokens de réinitialisation
-- ---------------------------------------------------------------------------
CREATE TABLE password_reset_tokens (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    token VARCHAR(255) NOT NULL UNIQUE,
    expires_at DATETIME NOT NULL,
    used BOOLEAN NOT NULL DEFAULT FALSE,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------------
-- 15) session_players — Joueurs dans une session
-- ---------------------------------------------------------------------------
CREATE TABLE session_players (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    game_session_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    role VARCHAR(50) NOT NULL DEFAULT 'PLAYER',
    score INT NOT NULL DEFAULT 0,
    is_ready BOOLEAN NOT NULL DEFAULT FALSE,
    is_spectator BOOLEAN NOT NULL DEFAULT FALSE,
    joined_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (game_session_id) REFERENCES game_sessions(id) ON DELETE CASCADE,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------------
-- 16) traitor_rounds — Rounds du Traître
-- ---------------------------------------------------------------------------
CREATE TABLE traitor_rounds (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    game_session_id BIGINT NOT NULL,
    round_number INT NOT NULL,
    traitor_id BIGINT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'ACTIVE',
    started_at DATETIME NULL,
    ended_at DATETIME NULL,
    FOREIGN KEY (game_session_id) REFERENCES game_sessions(id) ON DELETE CASCADE,
    FOREIGN KEY (traitor_id) REFERENCES users(id) ON DELETE SET NULL
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------------
-- 17) traitor_votes — Votes du Traître
-- ---------------------------------------------------------------------------
CREATE TABLE traitor_votes (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    traitor_round_id BIGINT NOT NULL,
    voter_id BIGINT NOT NULL,
    voted_user_id BIGINT NOT NULL,
    is_correct BOOLEAN NOT NULL DEFAULT FALSE,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (traitor_round_id) REFERENCES traitor_rounds(id) ON DELETE CASCADE,
    FOREIGN KEY (voter_id) REFERENCES users(id) ON DELETE CASCADE,
    FOREIGN KEY (voted_user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- ============================================================================
-- Index pour les performances
-- ============================================================================
CREATE INDEX idx_attempts_user ON attempts(user_id, started_at DESC);
CREATE INDEX idx_attempts_challenge ON attempts(challenge_id);
CREATE INDEX idx_progression_user ON progression(user_id);
CREATE INDEX idx_notifications_user ON notifications(user_id, is_read);
CREATE INDEX idx_session_players_session ON session_players(game_session_id);
CREATE INDEX idx_traitor_rounds_session ON traitor_rounds(game_session_id);
CREATE INDEX idx_traitor_votes_round ON traitor_votes(traitor_round_id);

-- ============================================================================
-- Données initiales (paramètres du jeu)
-- ============================================================================
INSERT INTO parametre_jeu (cle, valeur, description) VALUES
('xp_par_niveau', '100', 'XP requis par niveau'),
('max_joueurs_room', '10', 'Nombre maximum de joueurs par room'),
('duree_round_traitor', '120', 'Durée d\'un round Traître en secondes'),
('duree_escape_room', '600', 'Durée d\'une partie Escape Room en secondes');

-- ============================================================================
-- Fin du script mysterycity.sql
-- ============================================================================
