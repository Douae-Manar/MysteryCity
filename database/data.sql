-- ============================================================================
-- data.sql — Données initiales de Mystery City
-- ============================================================================
-- À exécuter APRÈS schema.sql.
-- Contenu :
--   1) 3 défis principaux (Bibliothèque=QUIZ, Forêt=MEMORY, Labo=LOGIC)
--      + 1 défi optionnel (Arène=QUIZ chronométré)
--   2) 5 questions pour le quiz de la Bibliothèque
--   3) 5 énigmes pour le défi logique du Laboratoire
--   4) 1 compte ADMIN  : admin@mysterycity.local / admin123
--   5) 3 joueurs de test pour le classement
--
-- Les mots de passe sont hachés en PBKDF2-HMAC-SHA256 (voir PasswordUtil.java)
-- Format : iterations:saltHex:hashHex
-- ============================================================================

USE mysterycity;

-- ---------------------------------------------------------------------------
-- 1) Défis / étapes (order_index = ordre dans la ville)
-- ---------------------------------------------------------------------------
INSERT INTO challenges (title, description, type, difficulty, order_index, xp_reward, is_active) VALUES
('La Bibliothèque',
 'Une vieille bibliothèque aux étagères immenses. Pour passer, prouvez vos connaissances avec un quiz de 5 questions.',
 'QUIZ', 'FACILE', 1, 50, TRUE),

('La Forêt mystérieuse',
 'Sous les arbres centenaires se cachent des symboles. Retrouvez les 6 paires avant que la nuit ne tombe.',
 'MEMORY', 'MOYENNE', 2, 70, TRUE),

('Le Laboratoire secret',
 'Un laboratoire d''alchimie baigné de lumière dorée. Retrouvez les 6 artefacts cachés pour percer le secret de l''atelier.',
 'LOGIC', 'MOYENNE', 3, 100, TRUE),

("L'Arène chronométrée",
 'Un colisée céleste où vos réflexes sont mis à l''épreuve : touchez les boucliers dorés et cristaux en 30 secondes tout en évitant les pièges !',
 'ARENA', 'DIFFICILE', 4, 120, TRUE);

-- ---------------------------------------------------------------------------
-- 2) Questions du Quiz — Bibliothèque (id_challenge = 1)
--    correct_option : A/B/C/D ; points : 20 chacune (max 100)
--    widget_type = RADIO : affiché comme cartes cliquables (quiz.js)
-- ---------------------------------------------------------------------------
INSERT INTO questions (id_challenge, question_text, option_a, option_b, option_c, option_d, correct_option, widget_type, points) VALUES
(1, 'Quel langage est principalement utilisé côté serveur dans Jakarta EE ?',
 'JavaScript', 'PHP', 'Java', 'Python', 'C', 'RADIO', 20),

(1, 'Quelle annotation déclare une Servlet en Jakarta EE ?',
 '@Servlet', '@WebServlet', '@Controller', '@Route', 'B', 'RADIO', 20),

(1, 'Quel composant gère le cycle de vie des beans CDI ?',
 'Tomcat', 'Le conteneur CDI (Weld)', 'MySQL', 'Le navigateur', 'B', 'RADIO', 20),

(1, 'Quelle API Jakarta sert à exposer des services REST ?',
 'JPA', 'JMS', 'JAX-RS', 'WebSocket', 'C', 'RADIO', 20),

(1, 'Quel objet transporte les données du contrôleur vers la JSP ?',
 'HttpServletRequest', 'HttpServletResponse', 'ServletContext', 'Filter', 'A', 'RADIO', 20);

-- ---------------------------------------------------------------------------
-- 3) Énigmes du Défi logique — Laboratoire (id_challenge = 3)
--    Pour le défi logique, option_a..d = NULL (saisie libre ou widget),
--    correct_option contient la réponse attendue (normalisée côté serveur).
--    widget_type varie pour rendre les énigmes interactives :
--       NUMPAD    → pavé numérique cliquable
--       YESNO     → gros boutons Oui / Non
--       SEQUENCE  → glisser-déposer pour ordonner une suite
--       TEXT      → champ texte libre (réponse non chiffrée)
-- ---------------------------------------------------------------------------
INSERT INTO questions (id_challenge, question_text, option_a, option_b, option_c, option_d, correct_option, widget_type, points) VALUES
(3, 'Quelle est la valeur suivante de la suite : 2, 4, 8, 16, ?',
 NULL, NULL, NULL, NULL, '32', 'NUMPAD', 20),

(3, 'Complétez la suite : 3, 6, 9, 12, ?',
 NULL, NULL, NULL, NULL, '15', 'NUMPAD', 20),

(3, 'Tous les gardiens portent une clé. Lina est gardienne. Porte-t-elle une clé ?',
 NULL, NULL, NULL, NULL, 'oui', 'YESNO', 20),

(3, 'Si 5 chats attrapent 5 souris en 5 minutes, combien faut-il de chats pour 100 souris en 100 minutes ?',
 NULL, NULL, NULL, NULL, '5', 'NUMPAD', 20),

(3, 'Trouvez le nombre manquant : 1, 1, 2, 3, 5, 8, ?',
 NULL, NULL, NULL, NULL, '13', 'NUMPAD', 20);

-- ---------------------------------------------------------------------------
-- 4) Compte ADMIN — admin@mysterycity.local / admin123
--    Hash PBKDF2 généré par scripts/generate_pbkdf2.py (65536 itérations, SHA-256)
-- ---------------------------------------------------------------------------
INSERT INTO users (username, email, password_hash, role, total_xp) VALUES
('admin', 'admin@mysterycity.local',
 '65536:5bd055b8c2d2898cd45b0e49ba99e1a3:64edf5b39779e3aec7d5db45db1ce966c323f8f75d87a3678188b7bba5027fb6',
 'ADMIN', 0);

-- ---------------------------------------------------------------------------
-- 5) Joueurs de test — password : player123
--    XP variées pour que le classement soit intéressant :
--      - ali     : 220 XP (niveau 4) — a réussi Biblio + Forêt + Labo
--      - sara    : 120 XP (niveau 3) — a réussi Biblio + Forêt
--      - yassine :  50 XP (niveau 2) — a réussi seulement Biblio
-- ---------------------------------------------------------------------------
INSERT INTO users (username, email, password_hash, role, total_xp) VALUES
('ali',     'ali@mysterycity.local',
 '65536:bdd1c0e541726dbb5f593442d3cbd8de:24b5c0b7f9f1c4902ffc76f77746cd55c40473bd60c4f433dbbd1895371b6b3b',
 'PLAYER', 220),
('sara',    'sara@mysterycity.local',
 '65536:bdd1c0e541726dbb5f593442d3cbd8de:24b5c0b7f9f1c4902ffc76f77746cd55c40473bd60c4f433dbbd1895371b6b3b',
 'PLAYER', 120),
('yassine', 'yassine@mysterycity.local',
 '65536:bdd1c0e541726dbb5f593442d3cbd8de:24b5c0b7f9f1c4902ffc76f77746cd55c40473bd60c4f433dbbd1895371b6b3b',
 'PLAYER', 50);

-- ---------------------------------------------------------------------------
-- 6) Progression pré-remplie pour les joueurs de test
--    (pour que home.jsp du Membre 1 affiche un état réaliste dès le départ)
--    Convention : la première étape est AVAILABLE pour un nouveau joueur ;
--    ici on simule l'avancement des 3 joueurs de test.
-- ---------------------------------------------------------------------------
INSERT INTO progression (id_user, id_challenge, status, best_score, reward_given) VALUES
-- ali (id_user=2) : Biblio COMPLETED, Forêt COMPLETED, Labo COMPLETED, Arène AVAILABLE
(2, 1, 'COMPLETED', 100, TRUE),
(2, 2, 'COMPLETED', 90,  TRUE),
(2, 3, 'COMPLETED', 80,  TRUE),
(2, 4, 'AVAILABLE', 0,   FALSE),
-- sara (id_user=3) : Biblio COMPLETED, Forêt COMPLETED, Labo AVAILABLE, Arène LOCKED
(3, 1, 'COMPLETED', 80,  TRUE),
(3, 2, 'COMPLETED', 70,  TRUE),
(3, 3, 'AVAILABLE', 0,   FALSE),
(3, 4, 'LOCKED',    0,   FALSE),
-- yassine (id_user=4) : Biblio COMPLETED, Forêt AVAILABLE, Labo LOCKED, Arène LOCKED
(4, 1, 'COMPLETED', 60,  TRUE),
(4, 2, 'AVAILABLE', 0,   FALSE),
(4, 3, 'LOCKED',    0,   FALSE),
(4, 4, 'LOCKED',    0,   FALSE);

-- ============================================================================
-- Fin du script data.sql
-- ============================================================================
