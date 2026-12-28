-- Migration idempotente : contenu de jeu généré par IA, BD = réserve de secours.

USE mysterycity;

-- 1. Catalogue de secours du jeu Objets Cachés
CREATE TABLE IF NOT EXISTS objets_cache (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    created_at DATETIME(6)  NOT NULL,
    emoji      VARCHAR(32)  NOT NULL,
    nom        VARCHAR(100) NOT NULL,
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Seed : 20 objets de secours
INSERT INTO objets_cache (created_at, emoji, nom)
SELECT NOW(6), t.emoji, t.nom
FROM (
    SELECT '🧪' AS emoji, 'fiole'        AS nom UNION ALL
    SELECT '⚗️',  'alambic'              UNION ALL
    SELECT '🔬',  'microscope'           UNION ALL
    SELECT '🧫',  'boîte de Pétri'       UNION ALL
    SELECT '🦠',  'microbe'              UNION ALL
    SELECT '💊',  'pilule'               UNION ALL
    SELECT '🩺',  'stéthoscope'          UNION ALL
    SELECT '🔭',  'télescope'            UNION ALL
    SELECT '🧬',  'ADN'                  UNION ALL
    SELECT '🗝️',  'vieille clé'          UNION ALL
    SELECT '📜',  'parchemin'            UNION ALL
    SELECT '🕷️',  'araignée'             UNION ALL
    SELECT '🐀',  'souris'               UNION ALL
    SELECT '🧀',  'fromage'              UNION ALL
    SELECT '🧂',  'sel'                  UNION ALL
    SELECT '📓',  'cahier'               UNION ALL
    SELECT '✏️',  'crayon'               UNION ALL
    SELECT '🖊️',  'stylo'                UNION ALL
    SELECT '📎',  'trombone'             UNION ALL
    SELECT '🖇️',  'chaine'
) AS t
WHERE NOT EXISTS (SELECT 1 FROM objets_cache);

-- 2. Défi #3 renommé : Objets Cachés & Puzzle
UPDATE challenges
SET title       = 'Objets Cachés & Puzzle',
    description = 'Cherchez les objets cachés dans le laboratoire puis reconstituez la carte puzzle.',
    updated_at  = NOW(6)
WHERE id = 3
  AND title <> 'Objets Cachés & Puzzle';

-- 3. Suppression des questions ENIGME (contenu jamais servi)
DELETE q FROM questions q
JOIN challenges c ON q.challenge_id = c.id
WHERE c.type = 'ENIGME';
