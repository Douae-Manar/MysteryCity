-- Seed des défis pour Mystery City
USE mysterycity;

-- Insérer les défis s'ils n'existent pas
INSERT IGNORE INTO challenge (id, location, nom, description, xp_requis, xp_gagne, niveau, seuil_reussite, duree_secondes, type, created_at) VALUES
(1, 'BIBLIOTHEQUE', 'Quiz Général', 'Teste tes connaissances', 0, 60, 1, 50, 120, 'QUIZ', NOW()),
(2, 'ARENE', 'Arène des Réflexes', 'Boucliers, cristaux, pièges', 0, 60, 1, 60, 30, 'ARENA', NOW()),
(3, 'ENIGMES', 'Énigmes d''Objets', 'Trouve les objets cachés', 0, 60, 1, 60, 300, 'ENIGME', NOW()),
(4, 'MEMORY', 'Jeu de Mémoire', 'Paires de cartes', 0, 60, 1, 60, 180, 'MEMORY', NOW()),
(5, 'ARENE', 'Arène - Niveau 2', 'Plus rapide', 60, 80, 2, 70, 25, 'ARENA', NOW()),
(6, 'ESCAPE_ROOM', 'Escape Room Coopératif', 'Résous les énigmes ensemble', 0, 100, 1, 70, 600, 'ESCAPE_ROOM', NOW());
