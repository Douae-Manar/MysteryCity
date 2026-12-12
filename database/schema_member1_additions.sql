-- ============================================================================
-- schema_member1_additions.sql — Tables supplémentaires pour le Membre 1
-- ============================================================================
-- Ce script complète schema.sql avec des tables utiles pour :
--   - Administration (logs d'actions admin)
--   - Gamification (badges/achievements)
--   - Notifications système
--
-- À exécuter APRÈS schema.sql et data.sql
-- ============================================================================

USE mysterycity;

-- ---------------------------------------------------------------------------
-- 7) admin_logs — Journal des actions d'administration (BF15-BF18)
--    Permet de tracer qui a fait quoi (CRUD sur challenges/questions/users)
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS admin_logs (
    id_log          BIGINT AUTO_INCREMENT PRIMARY KEY,
    id_user         BIGINT NOT NULL,
    action_type     VARCHAR(50)  NOT NULL,  -- CREATE_CHALLENGE, UPDATE_QUESTION, DELETE_USER, etc.
    target_type     VARCHAR(50)  NOT NULL,  -- CHALLENGE, QUESTION, USER
--    target_id       BIGINT,                   -- ID de l'objet modifié (nullable pour bulk ops)
    description     TEXT,                      -- Description lisible de l'action
    ip_address      VARCHAR(45),               -- IPv4 ou IPv6 de l'admin
    created_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_admin_logs_user
        FOREIGN KEY (id_user) REFERENCES users(id_user) ON DELETE CASCADE
) ENGINE=InnoDB;

-- Index pour filtrer les logs par admin ou par date
CREATE INDEX idx_admin_logs_user ON admin_logs(id_user, created_at DESC);
CREATE INDEX idx_admin_logs_type ON admin_logs(action_type, created_at DESC);

-- ---------------------------------------------------------------------------
-- 8) achievements — Badges/succès du jeu (gamification optionnelle)
--    Peut être utilisé par le Membre 1 pour les fonctionnalités avancées
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS achievements (
    id_achievement  BIGINT AUTO_INCREMENT PRIMARY KEY,
    code            VARCHAR(50)  NOT NULL UNIQUE,   -- FIRST_WIN, PERFECT_SCORE, SPEED_DEMON, etc.
    title           VARCHAR(100) NOT NULL,
    description     TEXT,
    icon_name       VARCHAR(50),                    -- nom du fichier icône SVG
    xp_reward       INT NOT NULL DEFAULT 0,          -- XP bonus pour l'achievement
    CONSTRAINT chk_achievements_xp CHECK (xp_reward >= 0)
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------------
-- 9) user_achievements — Liaison entre utilisateurs et achievements débloqués
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS user_achievements (
    id_user_achievement BIGINT AUTO_INCREMENT PRIMARY KEY,
    id_user         BIGINT NOT NULL,
    id_achievement  BIGINT NOT NULL,
    unlocked_at     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_achievements_user
        FOREIGN KEY (id_user) REFERENCES users(id_user) ON DELETE CASCADE,
    CONSTRAINT fk_user_achievements_achievement
        FOREIGN KEY (id_achievement) REFERENCES achievements(id_achievement) ON DELETE CASCADE,
    CONSTRAINT uk_user_achievement UNIQUE (id_user, id_achievement)
) ENGINE=InnoDB;

-- Index pour les achievements d'un utilisateur
CREATE INDEX idx_user_achievements_user ON user_achievements(id_user, unlocked_at DESC);

-- ---------------------------------------------------------------------------
-- 10) notifications — Notifications système pour les utilisateurs
--     (optionnel pour le Membre 1 - notifications d'admin, nouveaux défis, etc.)
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS notifications (
    id_notification BIGINT AUTO_INCREMENT PRIMARY KEY,
    id_user         BIGINT NOT NULL,
    type            VARCHAR(50)  NOT NULL,  -- CHALLENGE_UNLOCKED, NEW_ACHIEVEMENT, ADMIN_MESSAGE
    title           VARCHAR(200) NOT NULL,
    message         TEXT NOT NULL,
    link            VARCHAR(255),              -- Lien vers la page concernée
    is_read         BOOLEAN NOT NULL DEFAULT FALSE,
    created_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_notifications_user
        FOREIGN KEY (id_user) REFERENCES users(id_user) ON DELETE CASCADE
) ENGINE=InnoDB;

-- Index pour les notifications non lues d'un utilisateur
CREATE INDEX idx_notifications_unread ON notifications(id_user, is_read, created_at DESC);

-- ---------------------------------------------------------------------------
-- 11) sessions — Journal des sessions utilisateur (optionnel pour statistiques)
--     Permet de voir quand un utilisateur s'est connecté
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS user_sessions (
    id_session      BIGINT AUTO_INCREMENT PRIMARY KEY,
    id_user         BIGINT NOT NULL,
    session_id     VARCHAR(255) NOT NULL,       -- JSESSIONID
    ip_address      VARCHAR(45),
    user_agent      VARCHAR(500),               -- Navigateur
    login_at        DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    logout_at       DATETIME NULL,               -- NULL si session encore active
    CONSTRAINT fk_user_sessions_user
        FOREIGN KEY (id_user) REFERENCES users(id_user) ON DELETE CASCADE
) ENGINE=InnoDB;

-- Index pour l'historique de connexions
CREATE INDEX idx_user_sessions_user ON user_sessions(id_user, login_at DESC);

-- ============================================================================
-- Données initiales pour les tables ajoutées (optionnel)
-- ============================================================================

-- Quelques achievements de base pour commencer
INSERT INTO achievements (code, title, description, icon_name, xp_reward) VALUES
('FIRST_QUIZ', 'Premier Quiz', 'Complétez votre premier quiz avec succès', 'star', 10),
('PERFECT_SCORE', 'Score Parfait', 'Obtenez 100/100 sur n''importe quel défi', 'trophy', 25),
('SPEED_DEMON', 'Vitesse Éclair', 'Complétez un défi en moins de 30 secondes', 'lightning', 15),
('EXPLORER', 'Explorateur', 'Complétez tous les défis disponibles', 'compass', 50),
('MASTER', 'Maître de la Ville', 'Atteignez le niveau 5', 'crown', 100);

-- ============================================================================
-- Fin du script schema_member1_additions.sql
-- ============================================================================
