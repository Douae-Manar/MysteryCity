-- ============================================================================
-- schema_member1_additions_simple.sql - Version simplifiee
-- ============================================================================
USE mysterycity;

-- 1) admin_logs
CREATE TABLE IF NOT EXISTS admin_logs (
    id_log          BIGINT AUTO_INCREMENT PRIMARY KEY,
    id_user         BIGINT NOT NULL,
    action_type     VARCHAR(50)  NOT NULL,
    target_type     VARCHAR(50)  NOT NULL,
    target_id       BIGINT,
    description     TEXT,
    ip_address      VARCHAR(45),
    created_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_admin_logs_user
        FOREIGN KEY (id_user) REFERENCES users(id_user) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE INDEX idx_admin_logs_user ON admin_logs(id_user, created_at DESC);
CREATE INDEX idx_admin_logs_type ON admin_logs(action_type, created_at DESC);

-- 2) achievements
CREATE TABLE IF NOT EXISTS achievements (
    id_achievement  BIGINT AUTO_INCREMENT PRIMARY KEY,
    code            VARCHAR(50)  NOT NULL UNIQUE,
    title           VARCHAR(100) NOT NULL,
    description     TEXT,
    icon_name       VARCHAR(50),
    xp_reward       INT NOT NULL DEFAULT 0,
    CONSTRAINT chk_achievements_xp CHECK (xp_reward >= 0)
) ENGINE=InnoDB;

-- 3) user_achievements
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

CREATE INDEX idx_user_achievements_user ON user_achievements(id_user, unlocked_at DESC);

-- 4) notifications
CREATE TABLE IF NOT EXISTS notifications (
    id_notification BIGINT AUTO_INCREMENT PRIMARY KEY,
    id_user         BIGINT NOT NULL,
    type            VARCHAR(50)  NOT NULL,
    title           VARCHAR(200) NOT NULL,
    message         TEXT NOT NULL,
    link            VARCHAR(255),
    is_read         BOOLEAN NOT NULL DEFAULT FALSE,
    created_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_notifications_user
        FOREIGN KEY (id_user) REFERENCES users(id_user) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE INDEX idx_notifications_unread ON notifications(id_user, is_read, created_at DESC);

-- 5) user_sessions
CREATE TABLE IF NOT EXISTS user_sessions (
    id_session      BIGINT AUTO_INCREMENT PRIMARY KEY,
    id_user         BIGINT NOT NULL,
    session_id     VARCHAR(255) NOT NULL,
    ip_address      VARCHAR(45),
    user_agent      VARCHAR(500),
    login_at        DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    logout_at       DATETIME NULL,
    CONSTRAINT fk_user_sessions_user
        FOREIGN KEY (id_user) REFERENCES users(id_user) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE INDEX idx_user_sessions_user ON user_sessions(id_user, login_at DESC);

-- Donnees initiales achievements
INSERT INTO achievements (code, title, description, icon_name, xp_reward) VALUES
('FIRST_QUIZ', 'Premier Quiz', 'Completez votre premier quiz avec succes', 'star', 10),
('PERFECT_SCORE', 'Score Parfait', 'Obtenez 100/100 sur n importe quel defi', 'trophy', 25),
('SPEED_DEMON', 'Vitesse Eclair', 'Completez un defi en moins de 30 secondes', 'lightning', 15),
('EXPLORER', 'Explorateur', 'Completez tous les defis disponibles', 'compass', 50),
('MASTER', 'Maitre de la Ville', 'Atteignez le niveau 5', 'crown', 100);
