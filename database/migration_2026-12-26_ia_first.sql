-- ============================================================================
-- Migration : passage à l'architecture « IA-first » (26/12/2026)
--
-- Principe : en jeu, tout le contenu est généré par IA au lancement de la
-- partie. La BD ne sert plus que de réserve de secours (~3 éléments par jeu),
-- utilisée UNIQUEMENT si l'IA est indisponible.
--
-- Ce script est idempotent : il peut être rejoué sans risque (IF NOT EXISTS,
-- UPDATE ciblés, INSERT ... SELECT ... WHERE NOT EXISTS).
-- ============================================================================

USE mysterycity;

-- ----------------------------------------------------------------------------
-- 1. Table objets_cache : catalogue de secours du jeu « Objets Cachés »
--    (Laboratoire). En jeu normal, l'IA génère thème + objets + carte puzzle.
--    Cette table n'est lue QUE si l'IA est KO.
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS objets_cache (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    created_at DATETIME(6)  NOT NULL,
    emoji      VARCHAR(32)  NOT NULL,
    nom        VARCHAR(100) NOT NULL,
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Seed : 20 objets de secours (le jeu en pioche 10 par partie)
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

-- ----------------------------------------------------------------------------
-- 2. Défi #3 (Laboratoire) : renommé pour refléter le VRAI jeu.
--    Avant : « Énigmes du Laboratoire » (QCM — contenu mort, jamais joué).
--    Après : « Objets Cachés & Puzzle » (le vrai jeu du lieu).
-- ----------------------------------------------------------------------------
UPDATE challenges
SET title       = 'Objets Cachés & Puzzle',
    description = 'Cherchez les objets cachés dans le laboratoire puis reconstituez la carte puzzle.',
    updated_at  = NOW(6)
WHERE id = 3
  AND title <> 'Objets Cachés & Puzzle';

-- ----------------------------------------------------------------------------
-- 3. Nettoyage des questions « ENIGME » (contenu mort).
--    Le Laboratoire ne joue PAS de QCM : les questions de type ENIGME
--    générées pour ce défi n'étaient jamais servies au joueur.
--    On ne conserve que les questions du Quiz (challenge_id = 1).
-- ----------------------------------------------------------------------------
DELETE q FROM questions q
JOIN challenges c ON q.challenge_id = c.id
WHERE c.type = 'ENIGME';

-- ----------------------------------------------------------------------------
-- 4. Réserve de secours Quiz (Bibliothèque) : ~3 questions ACTIVES max.
--    Les questions générées par la maintenance restent INACTIVES
--    (active = 0) : l'admin les relit puis les active pour la réserve.
--    L'IA génère les questions en jeu ; la BD ne sert qu'en secours.
-- ----------------------------------------------------------------------------
-- Aucune donnée à migrer : l'état actif/inactif est géré par l'admin.
-- (Documenté ici pour mémoire : actif = réserve de secours utilisable.)

-- ----------------------------------------------------------------------------
-- 5. Énigmes Escape Room : réserve de secours.
--    En jeu, l'IA génère les 7 énigmes à chaque partie.
--    La table enigmes ne sert qu'en fallback — ~10 énigmes actives suffisent.
-- ----------------------------------------------------------------------------
-- Aucune donnée à migrer : idem, actif = réserve de secours.

-- ----------------------------------------------------------------------------
-- Récapitulatif de l'architecture IA-first :
--   Quiz Biblio     → IA à la volée | secours : ~3 questions/défi actives
--   Objets Cachés   → IA à la volée | secours : 20 objets (cette table)
--   Puzzle Labo     → IA (carte émojis) | secours : images statiques (code)
--   Escape Room     → IA à la volée | secours : ~10 énigmes actives
--   Memory/Arène/Traître → 100 % automatique, rien en BD
-- ----------------------------------------------------------------------------
